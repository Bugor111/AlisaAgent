package com.alisa.agent

/**
 * Полный набор эмоций. Имена файлов в assets:
 * joy, laugh, thoughtful, surprised, sleepy, caramel, idea, grumpy, shy (+ smile_closed для моргания)
 */
enum class Emotion(val asset: String) {
    JOY("joy.jpg"),
    LAUGH("laugh.jpg"),
    THOUGHTFUL("thoughtful.jpg"),
    SURPRISED("surprised.jpg"),
    SLEEPY("sleepy.jpg"),
    CARAMEL("caramel.jpg"),
    IDEA("idea.jpg"),
    GRUMPY("grumpy.jpg"),
    SHY("shy.jpg");

    /** Файл кадра с закрытыми глазами (если есть) — для зацикленного моргания. */
    val blinkAsset: String?
        get() = when (this) {
            JOY -> "smile_closed.jpg"
            else -> null
        }
}

/** События агента, которые порождают эмоции. */
enum class AgentEvent {
    TASK_STARTED, TASK_DONE, ERROR, FOUND_ITEM, IDLE, GREETING, GOODNESS_DETECTED
}

/**
 * Движок эмоций: превращает события агента в эмоцию лица.
 * Пока правила простые — позже сюда прикручивается оценка тона от языковой модели.
 */
class EmotionEngine(
    private val setEmotion: (Emotion) -> Unit,
    private val applyStatus: (String) -> Unit
) {
    private var last: Emotion = Emotion.JOY

    fun onEvent(event: AgentEvent, detail: String = "") {
        val emotion = when (event) {
            AgentEvent.TASK_STARTED    -> Emotion.THOUGHTFUL
            AgentEvent.TASK_DONE       -> Emotion.JOY
            AgentEvent.ERROR           -> Emotion.GRUMPY
            AgentEvent.FOUND_ITEM      -> Emotion.IDEA
            AgentEvent.GOODNESS_DETECTED -> Emotion.CARAMEL
            AgentEvent.GREETING        -> Emotion.JOY
            AgentEvent.IDLE            -> if (System.currentTimeMillis() % 2 == 0L) Emotion.SLEEPY else last
        }
        last = emotion
        setEmotion(emotion)
        applyStatus(detail)
    }
}
