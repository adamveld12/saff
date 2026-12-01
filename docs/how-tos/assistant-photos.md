# Ask the assistant about a photo

You can attach one photo to a message in the assistant chat. Gemini Nano reads it on your phone, so the photo never leaves your device.

## Attach a photo

1. Open the **Assistant** tab (see [Use the on-device assistant](assistant)).
2. Tap **+** in the search bar. If you don't see it, the assistant isn't ready (the model is downloading or unavailable) or your device's model can't take photos.
3. Choose **Camera** to take a photo, or **Gallery** to pick one. Backing out leaves the chat as it was.
4. The photo shows as a **Photo** chip under the tabs. Tap its **x** to remove it.
5. Type a question and press Go. With no text, the assistant describes the photo.

You can also share a photo from another app to Saffron. Saffron copies it, then the assistant chat opens with the photo attached; add your question and send. If the assistant isn't available, or your device's model can't read photos, Saffron shows a message and doesn't attach it.

## Good to know

- One photo per message. Attaching another replaces the first.
- The photo is sent once, scaled down to at most 768 pixels on its long side. It isn't saved: the chat history keeps only a **Photo** marker next to your question.
- Photos are kept in a temporary folder only until the answer is done, you remove the photo, you stop the reply, you start a new chat, you ask something else, or the capture is cancelled. When Saffron starts, it also clears leftovers older than 1 hour.
- Gallery and shared photos are copied into Saffron first, and only `content://` photos up to 20 MB are accepted; anything else shows an error.
- If a photo can't be read, the chat shows an error and nothing else changes.
- If there is no camera app, Saffron shows "No camera app found".
- If the model refuses photos, the **+** button disappears and stays hidden after restarts, until the on-device model is updated. Saffron then tries photos again. If Saffron could not tell the model version when it refused, photos stay off.
- If a reply is interrupted, **Retry** asks the same question again. It isn't offered for a photo question in a chat you reopened from history, because the photo is gone.

[All How Tos](./)
