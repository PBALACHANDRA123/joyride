package inc.`fun`.joyride

import android.app.*
import android.content.*
import android.media.*
import android.os.*
import android.speech.tts.TextToSpeech
import inc.`fun`.joyride.skydive.SkydiveForeground
import org.json.JSONObject
import inc.`fun`.joyride.skydive.SkydiveWindows
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.text.DateFormat
import java.util.*
import java.util.concurrent.Executors
import java.util.zip.ZipInputStream

class BroService : Service() {
    companion object {
        @Volatile var running = false
            private set
        private val worker = Executors.newSingleThreadExecutor()
    }
    private val tasks by lazy { BroTasks(this) }
    private val audio by lazy { getSystemService(AudioManager::class.java)!! }
    private val locked get() = getSystemService(KeyguardManager::class.java)!!.isKeyguardLocked
    private val busy get() = audio.mode != AudioManager.MODE_NORMAL
    private val cpu by lazy {
        getSystemService(PowerManager::class.java)!!.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Joyride:HeyBro")
            .apply { setReferenceCounted(false) }
    }
    private val main = Handler(Looper.getMainLooper())
    private val renew = object : Runnable {
        override fun run() {
            if (closed) return
            cpu.acquire(35*60000L)
            main.postDelayed(this,30*60000L)
        }
    }
    private var speech: TextToSpeech? = null
    @Volatile private var ready = false
    @Volatile private var closed = false
    private var started = false
    override fun onBind(intent: Intent?) = null
    private fun notification(line: String): Notification {
        val stop = PendingIntent.getService(this,802,Intent(this,javaClass).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this,"bro-mic").setSmallIcon(R.drawable.notification_cursor)
            .setContentTitle("Hey Bro · On-device assistant").setContentText(line)
            .setContentIntent(tasks.open()).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?,"Stop",stop).build()).build()
    }
    private fun status(line: String) {
        if (!closed) tasks.notes.notify(802,notification(line))
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") SkydiveForeground.active?.end()
        if (intent?.action == "stop" || checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED || !tasks.allowed() || tasks.notes.getNotificationChannel("bro-mic").importance == 0) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (started) return START_STICKY
        startForeground(802,notification("Preparing offline English recognition…"))
        started = true
        running = true
        renew.run()
        speech = TextToSpeech(this) { result ->
            if (!closed && result == TextToSpeech.SUCCESS) ready = (speech?.setLanguage(Locale.US) ?: -1) >= 0
        }
        worker.execute {
            try {
                Model(unpack()).use { model ->
                    Recognizer(model,16000f,"[\"hey bro\",\"[unk]\"]").use { wake ->
                        Recognizer(model,16000f).use { command ->
                            Recognizer(model,16000f,"""["lock my phone","unlock my phone","lock phone","unlock phone","lock screen","unlock screen","wake up phone","volume up","volume down","battery level","what time is it","cancel","[unk]"]""").use { short ->
                                listen(wake,command,short)
                            }
                        }
                    }
                }
            } catch (_: Exception) { failed() } catch (_: LinkageError) { failed() }
        }
        return START_STICKY
    }

    private fun failed() {
        if (closed) return
        tasks.notes.notify(803,Notification.Builder(this,"bro-alert").setSmallIcon(R.drawable.notification_cursor)
            .setContentTitle("Hey Bro stopped").setContentText("Check free space, microphone access and other calls. Tap to enable again.")
            .setAutoCancel(true).setContentIntent(tasks.open()).build())
        stopSelf()
    }
    private fun unpack(): String {
        val root = File(noBackupFilesDir,"speech-015")
        val dir = File(root,"vosk-model-small-en-us-0.15")
        val done = File(root,"ready")
        if (!done.exists()) {
            root.mkdirs()
            ZipInputStream(assets.open("hey-bro.zip").buffered()).use { zip ->
                while (true) {
                    if (closed) error("Stopped")
                    val entry=zip.nextEntry ?: break
                    val out=File(root,entry.name)
                    check(out.canonicalPath.startsWith(root.canonicalPath+"/"))
                    if (!entry.isDirectory) {
                        out.parentFile!!.mkdirs()
                        out.outputStream().use { zip.copyTo(it) }
                    }
                }
            }
            check(File(dir,"am/final.mdl").isFile)
            done.createNewFile()
        }
        return dir.absolutePath
    }
    private fun pause(ms: Long) {
        val end = SystemClock.elapsedRealtime()+ms
        while (!closed && SystemClock.elapsedRealtime()<end) Thread.sleep(80)
    }
    private fun listen(wake: Recognizer, command: Recognizer, short: Recognizer) {
        var errors=0
        val samples=ShortArray(1600)
        while (!closed) {
            val call=SkydiveForeground.active
            if (call == null && busy || call != null && call.muted != false) {
                status("Paused for another call or muted microphone")
                CallAudio.clear()
                while (!closed && SkydiveForeground.active === call &&
                    (if (call==null) busy else call.muted != false)) pause(350)
                continue
            }
            var mic: AudioRecord?=null
            val begin=SystemClock.elapsedRealtime()
            var text:String?=null
            try {
                wake.reset()
                CallAudio.clear()
                if (call==null) {
                    mic=AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,
                        AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,
                        maxOf(32000,AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)))
                    mic.startRecording()
                    check(mic.recordingState==AudioRecord.RECORDSTATE_RECORDING)
                }
                status(if (call==null) "Listening locally · Say Hey Bro" else "Using the Skydive microphone · Say Hey Bro")
                var until=0L
                while (!closed && SkydiveForeground.active === call &&
                    (if (call==null) !busy else call.muted==false)) {
                    val data=if (mic==null) CallAudio.next() ?: continue else samples
                    val n=mic?.read(data,0,data.size) ?: data.size
                    check(n>0)
                    if (until==0L) {
                        if (wake.acceptWaveForm(data,n) && BroRules.wake(JSONObject(wake.result).optString("text"))) {
                            status("Listening for a command…")
                            runCatching {
                                val tone=ToneGenerator(AudioManager.STREAM_MUSIC,55)
                                try { tone.startTone(ToneGenerator.TONE_PROP_BEEP,100);pause(150) }
                                finally { tone.release() }
                            }
                            CallAudio.clear()
                            command.reset()
                            short.reset()
                            until=SystemClock.elapsedRealtime()+9500
                        }
                    } else {
                        val finished=short.acceptWaveForm(data,n)
                        val complete=command.acceptWaveForm(data,n)
                        if (complete || SystemClock.elapsedRealtime()>=until || finished) {
                            val local=JSONObject(if (finished) short.result else short.finalResult).optString("text").trim()
                            val free=JSONObject(if (complete) command.result else command.finalResult).optString("text").trim()
                            text=if (BroRules.localCommand(local)!="task") local else free
                            break
                        }
                    }
                }
                errors=0
            } catch (e: RuntimeException) {
                mic?.release()
                mic=null
                if (SystemClock.elapsedRealtime()-begin>30000) errors=0
                val delay=BroRules.retryDelay(++errors) ?: 30000L
                status("Microphone unavailable · retrying in ${delay/1000}s")
                pause(delay)
                continue
            } finally { mic?.release() }
            if (!closed && SkydiveForeground.active === call && text!=null &&
                (if (call==null) !busy else call.muted==false)) {
                if (call!=null && BroRules.localCommand(text)=="task") continue
                val response=handle(text)
                if (response!=null && !closed) {
                    status(response)
                    if (ready && call==null) speech?.speak(response,TextToSpeech.QUEUE_FLUSH,null,"bro")
                    pause(450)
                    val end=SystemClock.elapsedRealtime()+6000
                    while (!closed && speech?.isSpeaking==true && SystemClock.elapsedRealtime()<end) pause(100)
                }
            }
        }
    }

    private fun requestUnlock() {
        if (closed) return
        val request=Intent(this,UnlockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val tap=PendingIntent.getActivity(this,804,request,PendingIntent.FLAG_IMMUTABLE)
        tasks.notes.notify(804,Notification.Builder(this,"bro-alert")
            .setSmallIcon(R.drawable.notification_cursor).setContentTitle("Hey Bro · Unlock phone")
            .setContentText("Tap to open Android unlock").setContentIntent(tap)
            .setTimeoutAfter(30000).setAutoCancel(true).build())
        runCatching { SkydiveWindows.instance?.startActivity(request) }
    }
    private fun handle(text: String): String? {
        if (text.isBlank()) return "Please say Hey Bro again"
        when (val action=BroRules.localCommand(text)) {
            "cancel" -> return "Cancelled"
            "time" -> return DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())
            "battery" -> return "Battery " + getSystemService(BatteryManager::class.java)!!
                .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) + " percent"
            "lock" -> {
                if (locked) return "Already locked"
                if (SkydiveWindows.instance==null) return "Enable Joyride Controls in Accessibility"
                main.post {
                    if (!closed && SkydiveWindows.instance?.performGlobalAction(
                        android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)!=true)
                        status("Android could not lock the phone")
                }
                return null
            }
            "unlock" -> {
                if (!locked && getSystemService(PowerManager::class.java)!!.isInteractive) return "Already unlocked"
                main.post { requestUnlock() }
                return "Use Android to unlock"
            }
            "up","down" -> return runCatching {
                SkydiveForeground.active?.let { return if (it.volume(action=="up")) "Volume $action" else "Volume unavailable" }
                if (audio.isVolumeFixed) return "Volume unavailable"
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                    if (action=="up") AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,AudioManager.FLAG_SHOW_UI)
                "Volume $action"
            }.getOrDefault("Volume unavailable")
        }
        if (locked) return "Unlock your phone and try again"
        if (text.startsWith("remember ")) return if (tasks.add(text.removePrefix("remember "))) "Note saved" else "Memory full"
        BroRules.reminder(text)?.let { (mins,body) ->
            return if (tasks.add(body,System.currentTimeMillis()+mins*60000L)) "Reminder set for $mins minutes" else "Memory full"
        }
        if (!tasks.add(text,System.currentTimeMillis())) return "Memory full"
        return "Tap the notification to review your task"
    }
    override fun onDestroy() {
        closed=true
        running=false
        main.removeCallbacksAndMessages(null)
        if (cpu.isHeld) cpu.release()
        CallAudio.clear()
        tasks.notes.cancel(804)
        speech?.shutdown()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
