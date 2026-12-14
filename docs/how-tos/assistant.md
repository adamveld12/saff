# Use the on-device assistant

The assistant is a chat inside Saffron's search. It runs Gemini Nano on your phone through Google's ML Kit agent API. You ask in plain words and it uses Saffron's own tools to do the work.

## Requirements

- Android 16 or later.
- A supported Gemini Nano model. It may need to download the first time.
- The device's account must join the [AICore Developer Preview](https://developers.google.com/ml-kit/genai/aicore-dev-preview). The API is still in preview.

If the model isn't available, the Assistant tab and the Assistant settings don't appear.

## Open the assistant

You can also swipe down on the home screen. This is on by default when the assistant is available. You can change it in **Search settings > Gestures**.

1. Tap the **Search** bar on the home screen.
2. Tap the **Assistant** tab. While the model downloads, the tab reads **Preparing assistant** with a percentage.
3. Type your question under **Ask the assistant** and press Go.

You can also type in the **All** tab and tap **Ask the assistant: "..."** at the end of the results.

![The assistant chat: a request to put Mail, Calendar and Docs in a Work drawer, a tool card for "Add app to drawer", and the assistant's reply.](images/assistant-chat.png)

## What it can do

- Open an installed app.
- Search the web in your browser, using your chosen search engine.
- Look up apps and device actions, like the search bar does.
- Run device actions: flashlight, brightness, volume and ringer mode, auto-rotate, screen timeout, touch vibration, Do Not Disturb, maps, navigation, opening the dialer, a text or an email draft, sharing text, and play, pause, next and previous for music (the Now playing action). The assistant never calls or sends for you: it opens the other app and you finish there. It only offers actions an app on your phone can handle. You can also ask for the current state, such as "is Do Not Disturb on?", for the flashlight, brightness, volumes, ringer mode, auto-rotate, screen timeout, touch vibration, Do Not Disturb, airplane mode, Wi-Fi, Bluetooth, battery, battery saver, location and what is playing (the assistant can read these last ones but not change them). For volume it takes a stream (media, ring, alarm or notification) and a level from 0 to 100; for the ringer, ring, vibrate or silent.
- List, create, rename, delete, reorder and pin drawers, set their layout and show or hide app names.
- Add, remove and reorder apps in a drawer.
- Show how often you launch apps.
- Set timers and alarms in your clock app, and open its timers or alarms. Do Not Disturb is one of the device actions above. See [Timers, alarms and Do Not Disturb](clock-and-dnd).
- List, find and read calendar events, and start a new event in your calendar app. See [Calendar](assistant-calendar).
- Read a photo you attach with **+**. See [Ask the assistant about a photo](assistant-photos).
- Answer how-to questions about the launcher (see [Tips](tips)).
- Show or change search settings. It can change settings like the swipe-down gesture, but not the custom search URL or its own approval setting.

Each change shows as a tool card in the chat. Tap **Show more** on a card to read a long result.

## Approvals

Saffron can ask before the assistant changes something. An approval card lists what it is about to do, with a button to confirm or cancel. Pick the mode in **Search settings** → **Assistant** → **Approvals**:

- **Ask before every change**: includes changing the flashlight, brightness, volume, ringer, auto-rotate, screen timeout, touch vibration or Do Not Disturb, and music controls. Actions that only open another app never ask.
- **Ask before deleting or renaming** (the default)
- **Never ask (YOLO)**

The assistant can make mistakes, so review its changes.

## Chat controls

- **+** (button in the search bar) attaches a photo from the camera or gallery.
- **New chat** (button in the search bar) starts a fresh conversation.
- The round stop button (a square) beside a reply that is still streaming ends it.
- If a reply stops after too many steps, tap **Continue**.
- The assistant only runs while Saffron is on screen. If you leave, the reply stops and **Retry** appears.
- When the assistant itself opens another app (a timer, an alarm, the calendar, a map), it can carry on if you are back within a few seconds. If not, the reply ends on what the action reported, with no **Retry**, so the action is not repeated. **Retry** is also left out whenever the assistant had already changed something before you left.
- Before you start a chat, the **Assistant** tab lists your saved chats. Typing filters the list; press enter to ask what you typed as a new chat, even if chats match. If nothing matches what you typed, the list is replaced by the hint **Press enter to ask**. Tap a chat to read it, or long-press it to delete it. With chat history off it reads **Send a prompt to begin**. The new chat button on the search bar returns to this list.

## Assistant settings

Open **Search settings** by long-pressing the search bar on home. The **Assistant** card has:

1. **Approvals**: the three modes above, as **Always**, **Deleting** and **Never**. A line under the control says what the chosen one does.
2. **Gemini Nano 4**: which model runs the assistant. **Flash** (default) is quicker and uses less battery. **Thinking** is smarter but slower, and uses more memory and battery. Changing it re-checks the model. If the model you picked isn't available on your phone but the other one is, Saffron uses the other and a line says so, such as "Flash isn't available on this phone, using Thinking". Your choice is not changed.
3. **System prompt**: extra instructions for the assistant. They apply to new chats.
4. **Chat history**: how many saved chats to keep: **0**, **30**, **100** or **All**.
5. **Resume chat**: when opening search resumes the last chat. Choose **Keep** (always continue the last chat), **30s**, **1m**, **5m** or **Never**: after that long away Saffron starts a new chat, and **Never** always does. A line under the control says what the chosen one does.
6. **Retain multi-turn chats only**: saves only chats with at least two questions.
7. **Wipe history**: deletes all saved chats and the current chat, after you confirm.

Below it, the **Calendar** card lists your calendars with checkboxes (after **Allow calendar access**): the ones the assistant may read. See [Calendar](assistant-calendar).

![The Assistant card in Search settings: Approvals, System prompt, Chat history, Resume chat, Retain multi-turn chats only and Wipe history.](images/assistant-settings.png)

## Developer: assistant backend

With dev mode on (**Search settings** → **Developer** → **Enable dev mode**), **Assistant backend** picks what runs the assistant:

- **Agent runner (ML Kit agent API)**: All of Saffron's tools are available from the start.
- **Prompt API (own chat loop, can continue saved chats)**: the default. Saffron runs the chat itself on the ML Kit Prompt API, which has a small context of about 4,000 tokens. It starts with a few tools (device actions such as torch, brightness, volume, Do Not Disturb, navigation, calls and music in one step, open an app, search the web, search the launcher for apps and actions (it only runs the best matching action, such as the flashlight, when the model asks it to), list drawers and a tool finder) and loads others, such as timers, calendar or drawer editing, when you ask for them; they stay loaded for the rest of that chat. The tool finder loads a whole area at once: asking about drawers loads every drawer tool. The model also sees your drawers and their apps. Older messages and tool results drop out of what the model sees when the chat gets long. With this backend, a saved chat you open can be continued by asking a new question, and the last chat comes back after Saffron restarts (**Resume chat** still decides whether opening search starts a new one, counting from the chat's last message, also after a restart). When the on-device AI is busy or out of its battery quota, the error says when to try again.

Changing the backend does not clear the current chat.

### Pick tools before each question

With the Prompt API backend, **Pick tools before each question** (off by default) asks Google's on-device [Decisions API](https://developers.google.com/ml-kit/genai/decision/android) about each question before the model answers. It judges which areas the question needs (timers and alarms, calendar, drawers or search settings, two at most) and which tool should run first, looking at an attached photo too. Those tools load at once, so a request like "wake me at 7" or a photo of a flyer can go straight to the alarm or the calendar. The chat shows this as a tool finder card, and when the picker is confident the card names the likely first step. The first time, it downloads its model and picks nothing until the download ends. When the picker is unavailable or unsure, nothing loads and the assistant finds tools itself as before. Everything runs on the phone.

### Run assistant eval

Below the backend options, **Run assistant eval** (shown when the assistant is available) sends 24 fixed requests, such as "turn on the flashlight", "wake me at 7" or "set a timer for 5 minutes", to the Prompt API model. Nothing is executed: only the model's first tool call for each request is recorded and compared with the tool and argument expected. The result lists each request as **Pass** or **Fail** with the call the model made, the total passed, and the size of the system prompt in words and in tokens (counted with the tools it ships with). With **Pick tools before each question** on, each request goes through the picker first, so a timer request passes when the model calls setTimer straight away as well as when it calls the tool finder. Use it after changing the system prompt or the tool descriptions, and to compare the picker on and off.

![The assistant eval results in Developer settings.](images/assistant-eval.png)

## Privacy

Your prompts and the model's processing stay on your device. Saffron has no internet permission. Web searches hand your query to your browser and search engine. See the [privacy policy](../privacy).

[All How Tos](./)
