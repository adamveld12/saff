package com.vdhsn.saff.launcher

import android.graphics.Bitmap
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.decision.Content
import com.google.mlkit.genai.decision.DecisionMaker
import com.google.mlkit.genai.decision.DecisionMaking
import com.google.mlkit.genai.decision.ImagePart
import com.google.mlkit.genai.decision.TextPart
import com.google.mlkit.genai.decision.booleanQuestion
import com.google.mlkit.genai.decision.choiceQuestion
import com.google.mlkit.genai.decision.decisionRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** A tool group the picker can load before the model's first reply, and the statement it judges true or false for a request. */
data class RoutedGroup(val group: String, val statement: String)

/** The groups searchTools would otherwise load, each with everyday wordings, since the picker sees only the request (and its photo). */
val ROUTED_GROUPS = listOf(
    RoutedGroup("clock", "The user wants a timer or an alarm, such as \"wake me at 7\", \"get me up early\", \"remind me in 10 minutes\", \"set a timer\" or \"cancel my alarm\"."),
    RoutedGroup("calendar", "The request is about the calendar or a dated event, such as \"what's on Thursday\", \"am I free\", \"when is my meeting\" or adding an event, including a photo of a flyer, ticket or invite with a date."),
    RoutedGroup("drawer", "The user wants to see or change the launcher's drawers, folders or hot bar: create, rename, delete, sort, pin, show labels, or add or remove apps."),
    RoutedGroup("settings", "The user wants to see or change the launcher's search settings, such as the search engine, results, chat history, or swipe and keyboard options."),
)

/** The id of the question that picks the first tool, and its option for answering in words. */
const val NEXT_TOOL = "next"
const val NO_TOOL = "answer"

/** Rarely the first step, left out because a choice question takes at most 26 options; they still load with the drawer group. */
private val UNSUGGESTED = setOf("setDrawerLayout", "setDrawerPinned", "setDrawerLabels", "removeAppFromDrawer", "reorderDrawers", "reorderAppsInDrawer")

/** The tools the picker can suggest as the first call, with a short description each: at most 25, so the answer-in-words option fits. */
fun suggestableTools(registry: List<ToolDef>) = registry.filter { it.name != SEARCH_TOOLS && it.name !in UNSUGGESTED }.take(25)

/** What the picker judged: each group's chance of being needed, and the likeliest first tool with its confidence. */
data class Routing(val groups: Map<String, Float> = emptyMap(), val next: String? = null, val nextConfidence: Float = 0f)

/** A group is loaded when the picker gives it at least this chance; a suggestion is shown from this confidence. */
const val ROUTE_MIN = 0.5f
const val SUGGEST_MIN = 0.5f
const val MAX_ROUTED = 2

/** The groups to load for [routing]: at most [MAX_ROUTED] above [ROUTE_MIN], likeliest first, plus the suggested tool's own group. */
fun routedGroups(registry: List<ToolDef>, routing: Routing): List<String> {
    val picked = routing.groups.filterValues { it >= ROUTE_MIN }.entries.sortedByDescending { it.value }.take(MAX_ROUTED).map { it.key }
    val suggested = suggestedTool(registry, routing)?.group
    return (picked + listOfNotNull(suggested)).distinct()
}

/** The tool the picker is confident should run first; null for an answer in words or a low confidence. */
fun suggestedTool(registry: List<ToolDef>, routing: Routing) =
    routing.next?.takeIf { it != NO_TOOL && routing.nextConfidence >= SUGGEST_MIN }?.let { name -> registry.find { it.name == name } }

/** The turns that load what [routing] picked for the newest question of [turns]: see [preloadedTurns]. */
fun routedTurns(registry: List<ToolDef>, routing: Routing, turns: List<Turn>) =
    preloadedTurns(registry, routedGroups(registry, routing), suggestedTool(registry, routing), activeTools(registry, turns).map { it.name }.toSet())

/** Decides, before the model's first reply, which tool groups a request needs and which tool should run first. */
interface ToolRouterService {
    /** Which groups [request] (and its [photo]) needs, and which of [tools] should run first. */
    suspend fun route(request: String, photo: Bitmap?, tools: List<ToolDef>): Routing
    fun close()
}

/** The ML Kit Decisions API on Gemini Nano: one prefill pass answers every question, and nothing leaves the phone. Any failure routes nothing, so searchTools still works. */
class MlKitToolRouterService : ToolRouterService {
    private var maker: DecisionMaker? = null
    private var downloading = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override suspend fun route(request: String, photo: Bitmap?, tools: List<ToolDef>): Routing = try {
        val client = maker ?: DecisionMaking.getClient().also { maker = it }
        when (client.checkStatus()) {
            FeatureStatus.AVAILABLE -> decide(client, request, photo, suggestableTools(tools))
            FeatureStatus.DOWNLOADABLE -> Routing().also { startDownload(client) }
            else -> Routing()
        }
    } catch (e: CancellationException) { throw e } catch (_: Exception) { Routing() }

    private suspend fun decide(client: DecisionMaker, request: String, photo: Bitmap?, tools: List<ToolDef>): Routing {
        val text = TextPart("The user asks their phone's launcher assistant: $request")
        val state = if (photo != null) Content(ImagePart(photo), text) else Content(text)
        val response = client.decide(decisionRequest(state = state) {
            ROUTED_GROUPS.forEach { booleanQuestion(it.group, it.statement) }
            choiceQuestion(NEXT_TOOL, "Which tool should the assistant call first?") {
                tools.forEach { option(it.name, it.description.substringBefore(". ")) }
                option(NO_TOOL, "No tool: answer in words")
            }
        })
        val next = response.choiceResult(NEXT_TOOL)
        return Routing(
            ROUTED_GROUPS.mapNotNull { g -> response.booleanResult(g.group)?.let { g.group to it.probabilityTrue.toFloat() } }.toMap(),
            next?.selectedLabel,
            next?.confidence?.toFloat() ?: 0f,
        )
    }

    private fun startDownload(client: DecisionMaker) {
        if (downloading) return
        downloading = true
        scope.launch { try { client.download().collect {} } catch (e: CancellationException) { throw e } catch (_: Exception) { } finally { downloading = false } }
    }

    override fun close() {
        maker?.close()
        maker = null
    }
}
