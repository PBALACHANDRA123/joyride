package inc.`fun`.joyride

import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit

/** A bounded local tap on the existing WebRTC input avoids opening two microphones. */
internal object CallAudio {
    private val queue = ArrayBlockingQueue<ShortArray>(35)
    fun clear() = queue.clear()
    fun next(): ShortArray? = queue.poll(150, TimeUnit.MILLISECONDS)
    fun offer(data: ByteArray, rate: Int, channels: Int) {
        val pcm = convert(data, rate, channels)
        if (pcm.isNotEmpty() && !queue.offer(pcm)) {
            queue.poll()
            queue.offer(pcm)
        }
    }
    fun convert(data: ByteArray, rate: Int, channels: Int): ShortArray {
        if (rate !in 8000..192000 || channels !in 1..2) return ShortArray(0)
        val frames = data.size / (2 * channels)
        return ShortArray((frames * 16000L / rate).toInt()) { n ->
            val first = (n.toLong() * rate / 16000).toInt()
            val end = minOf(frames, maxOf(first+1, ((n+1L)*rate/16000).toInt()))
            var sum = 0
            for (i in first*channels until end*channels) {
                sum += (data[2*i].toInt() and 255) or (data[2*i+1].toInt() shl 8)
            }
            (sum / ((end-first)*channels)).toShort()
        }
    }
}
