package com.vibe.assistant.tools

import org.json.JSONArray
import org.json.JSONObject

/** The function declarations Gemini Live gets — the phone's abilities, described for the model. */
object ToolSpecs {
    private fun obj(vararg props: Pair<String, JSONObject>, required: List<String> = emptyList()): JSONObject {
        val p = JSONObject()
        for ((k, v) in props) p.put(k, v)
        return JSONObject().put("type", "OBJECT").put("properties", p).apply {
            if (required.isNotEmpty()) put("required", JSONArray(required))
        }
    }

    private fun str(desc: String) = JSONObject().put("type", "STRING").put("description", desc)
    private fun bool(desc: String) = JSONObject().put("type", "BOOLEAN").put("description", desc)
    private fun int(desc: String) = JSONObject().put("type", "INTEGER").put("description", desc)
    private fun enum(desc: String, vararg values: String) =
        JSONObject().put("type", "STRING").put("description", desc).put("enum", JSONArray(values.toList()))

    private fun fn(name: String, desc: String, params: JSONObject? = null) =
        JSONObject().put("name", name).put("description", desc).apply { params?.let { put("parameters", it) } }

    /**
     * Jobs that take many seconds. Declared NON_BLOCKING when [background] is on: Gemini
     * hands them to the screen agent and keeps talking; the result comes back later.
     */
    val BACKGROUND = setOf("do_task", "take_photo", "send_voice_message", "whatsapp_message")

    fun all(screenControl: Boolean, background: Boolean = false): JSONArray {
        val list = mutableListOf(
            fn("find_contact", "Search the phone's contacts by name. Returns matching names and numbers.",
                obj("name" to str("Name as the user said it"), required = listOf("name"))),
            fn("call_contact", "Place a phone call to a contact name or a phone number. Works while locked.",
                obj("to" to str("Contact name or phone number"),
                    "confirmed" to bool("True if the user already confirmed which person/number"),
                    "sim" to int("1 or 2 if the user said which SIM to call from; omit otherwise"),
                    required = listOf("to"))),
            fn("answer_call", "Answer the phone call that is ringing right now.",
                obj("speaker" to bool("Put the call on loudspeaker"))),
            fn("reject_call", "Reject the ringing incoming call. Optionally text the caller a short reply " +
                "(e.g. 'ব্যস্ত আছি, পরে কল দিচ্ছি') — only if the user asked for it.",
                obj("reply_sms" to str("Optional SMS to send to the caller after rejecting"))),
            fn("end_call", "Hang up the current phone call."),
            fn("send_sms", "Send an SMS text message. First call with confirmed=false to get the read-back, " +
                "then with confirmed=true only after the user clearly agreed.",
                obj("to" to str("Contact name or phone number"),
                    "message" to str("The exact message text"),
                    "confirmed" to bool("User has confirmed recipient and text"),
                    required = listOf("to", "message", "confirmed"))),
            fn("whatsapp_message", "Send a WhatsApp text message to a contact — fast and direct. Use this (not do_task) " +
                "for WhatsApp texts. First call with confirmed=false to get the read-back, then confirmed=true after a yes.",
                obj("to" to str("Contact name or phone number"),
                    "message" to str("The exact message text"),
                    "confirmed" to bool("User has confirmed recipient and text"),
                    required = listOf("to", "message", "confirmed"))),
            fn("send_voice_message", "Record the message in YOUR (Vibe's) voice and send it as a voice message, " +
                "on WhatsApp by default. First confirmed=false for the read-back, then confirmed=true after a yes.",
                obj("to" to str("Contact name or phone number"),
                    "message" to str("EXACTLY the words the user said to send, word for word, in their language. " +
                        "Add nothing (no greeting, no 'this is a message from'), change nothing."),
                    "app" to enum("Which app", "whatsapp", "telegram", "messenger", "other"),
                    "confirmed" to bool("User has confirmed recipient and text"),
                    required = listOf("to", "message", "confirmed"))),
            fn("open_app", "Open an installed app by its name (English name works best, e.g. WhatsApp, Camera).",
                obj("app" to str("App name"), required = listOf("app"))),
            fn("youtube_play", "Search YouTube and play the first matching video (songs, videos).",
                obj("query" to str("What to play"), required = listOf("query"))),
            fn("web_search", "Open a Google search in the browser so the user can see results.",
                obj("query" to str("Search text"), required = listOf("query"))),
            fn("open_url", "Open a web address in the browser.",
                obj("url" to str("Full URL"), required = listOf("url"))),
            fn("media_control", "Control whatever music/video is playing.",
                obj("action" to enum("What to do", "play", "pause", "toggle", "next", "previous"),
                    required = listOf("action"))),
            fn("set_volume", "Set the phone volume.",
                obj("level" to int("0 to 100 percent"),
                    "stream" to enum("Which volume", "media", "ring", "alarm", "call"),
                    required = listOf("level"))),
            fn("flashlight", "Turn the torch / flashlight on or off.",
                obj("on" to bool("true = on"), required = listOf("on"))),
            fn("set_alarm", "Set an alarm.",
                obj("hour" to int("0-23"), "minute" to int("0-59"), "label" to str("Optional label"),
                    required = listOf("hour", "minute"))),
            fn("set_timer", "Start a countdown timer.",
                obj("seconds" to int("Length in seconds"), "label" to str("Optional label"),
                    required = listOf("seconds"))),
            fn("open_settings", "Open a settings screen.",
                obj("page" to enum("Which page", "main", "wifi", "bluetooth", "mobile_data", "display",
                    "sound", "battery", "location", "apps", "hotspot", "airplane"),
                    required = listOf("page"))),
            fn("phone_action", "System actions: go home, back, recent apps, notifications, quick settings, " +
                "lock the phone, take a screenshot.",
                obj("action" to enum("Action", "home", "back", "recents", "notifications",
                    "quick_settings", "lock", "screenshot"), required = listOf("action"))),
            fn("phone_status", "Battery level, charging, network, time, and whether the phone is locked."),
            fn("unlock_phone", "Unlock the phone. If self-unlock is set up, Vibe types the saved PIN itself; " +
                "otherwise it brings up the unlock screen and waits for the user's fingerprint/face/PIN."),
            fn("save_unlock_pin", "Save the phone's lock-screen PIN that the user just told you, so Vibe can unlock " +
                "the phone itself later. Stored encrypted on the phone, never in memory. Never repeat the PIN aloud.",
                obj("pin" to str("The digits of the PIN"), required = listOf("pin"))),
            fn("change_setting", "Change one of Vibe's OWN settings — only when the user tells you to (\"সেটিংস থেকে " +
                "চালু করে নাও\", \"Search বন্ধ করো\") or says yes after you suggested it. setting=list shows all current values. " +
                "API keys, the PIN and self-unlock can't be changed by voice.",
                obj("setting" to enum("Which setting", "list", "google_search", "barge_in", "near_voice", "near_voice_strong",
                    "show_transcript", "overlay", "lock_screen_show", "call_announce", "ask_before_send", "push_to_talk",
                    "volume_key_talk", "auto_update", "talk_only", "custom_agent", "wake_word", "call_sim",
                    "sleep_minutes", "voice", "model", "screen_control_accessibility"),
                    "value" to str("on / off, a number (call_sim 0-2, sleep_minutes), a voice name, or a model id"),
                    required = listOf("setting"))),
            fn("remember", "Save a durable fact about the user to long-term memory.",
                obj("fact" to str("One short sentence"),
                    "category" to enum("Kind", "name", "people", "likes", "habits", "work", "dates", "places", "other"),
                    required = listOf("fact"))),
            fn("forget", "Remove facts from long-term memory that mention the given text.",
                obj("about" to str("What to forget"), required = listOf("about"))),
            fn("end_conversation", "Go silent: end the conversation and go back to waiting for \"হেই Vibe\". " +
                "Call it right away when the user says মিউট হও / চুপ করো / চুপ থাকো / বন্ধ হয়ে যাও / ঘুমাও / mute / bye."),
        )
        if (screenControl) {
            list += fn("look_at_screen", "SEE the screen: takes a screenshot and shows it to you as an image. " +
                "Use when the user says 'দেখো তো', 'স্ক্রিনে কী আছে', asks about a picture, video, game or anything visual.")
            list += fn("share_screen", "Start or stop LIVE screen sharing, like Gemini Live: while on, you keep " +
                "receiving the phone screen as images whenever it changes, so you can watch and talk about it. " +
                "Turn on ONLY when the user explicitly asks (\"স্ক্রিন শেয়ার করো\" / \"আমার স্ক্রিন দেখো\"), never by yourself; off when they say stop.",
                obj("on" to bool("true = start, false = stop"), required = listOf("on")))
            list += fn("do_task", "The ONLY way to do anything inside apps: Vibe's screen agent opens, taps, types, " +
                "scrolls and checks the screen itself, for whole jobs and single steps alike — " +
                "e.g. 'send \"I am coming\" to Rahim on Messenger', 'scroll down', 'open the second video'. " +
                "Give a complete, specific goal. Returns what was done (VERIFIED) or why not.",
                obj("goal" to str("The full goal, with names and exact text"), required = listOf("goal")))
            list += fn("take_photo", "Take a photo with the phone's camera right now (opens the camera and presses " +
                "the shutter once, then checks a new photo was taken).",
                obj("camera" to enum("Which camera", "back", "front")))
        }
        if (background) list.filter { it.optString("name") in BACKGROUND }.forEach { it.put("behavior", "NON_BLOCKING") }
        return JSONArray(list)
    }
}
