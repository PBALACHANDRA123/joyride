package inc.`fun`.joyride

import android.app.*
import android.content.*
import android.media.AudioManager

import android.widget.*
import java.text.DateFormat
import java.util.Date
import org.json.JSONObject

internal object BroRules {
    fun wake(text: String) = text.trim().lowercase() == "hey bro"
    fun retryDelay(failures: Int) = when (failures) {
        1 -> 1000L
        2 -> 3000L
        3 -> 9000L
        else -> null
    }
    fun reminder(text: String): Pair<Int,String>? {
        val match = Regex("remind me in (\\w+) minutes? (?:to )?(.+)").matchEntire(text) ?: return null
        val (num, body) = match.destructured
        val mins = num.toIntOrNull() ?: listOf("", "one","two","three","four","five","six","seven","eight","nine","ten",
            "eleven","twelve","thirteen","fourteen","fifteen").indexOf(num)
        return if (mins in 1..1440 && body.isNotBlank()) mins to body.trim() else null
    }
    fun localCommand(text: String) = when (text.trim().lowercase()) {
        "volume up", "turn it up" -> "up"
        "volume down", "turn it down" -> "down"
        "time", "what time is it", "what is the time" -> "time"
        "battery", "battery level", "battery status" -> "battery"
        "lock phone", "lock my phone", "lock the phone", "lock screen", "lock my screen" -> "lock"
        "unlock phone", "unlock my phone", "unlock the phone", "unlock screen", "unlock my screen", "wake up phone" -> "unlock"
        "stop listening" -> "cancel"
        "cancel", "never mind" -> "cancel"
        else -> "task"
    }
}

internal data class BroItem(val id: Int, val text: String, val due: Long, val lowerVolume: Boolean = false)
internal class BroTasks(val ctx: Context) {
    private val db = ctx.getSharedPreferences("bro-local", Context.MODE_PRIVATE)
    private val alarms = ctx.getSystemService(AlarmManager::class.java)!!
    val notes get() = ctx.getSystemService(NotificationManager::class.java)!!
    init {
        notes.createNotificationChannel(NotificationChannel("bro-alert","Bro tasks",NotificationManager.IMPORTANCE_HIGH))
        notes.createNotificationChannel(NotificationChannel("bro-mic","Hey Bro listener",NotificationManager.IMPORTANCE_LOW))
    }
    fun allowed() = notes.areNotificationsEnabled() && notes.getNotificationChannel("bro-alert").importance != 0
    fun open() = PendingIntent.getActivity(ctx, 801, Intent(ctx, MainActivity::class.java)
        .setAction("inc.fun.joyride.BRO").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
    fun alarm(id: Int): PendingIntent = PendingIntent.getBroadcast(ctx,id,
        Intent(ctx,BroAlarm::class.java).putExtra("id",id),PendingIntent.FLAG_IMMUTABLE)
    fun items() = db.all.filterKeys { it.startsWith("item") }.map { (key, raw) ->
        val value = JSONObject(raw as String)
        BroItem(key.removePrefix("item").toInt(),value.getString("text"),value.getLong("due"),value.optBoolean("lowerVolume"))
    }.sortedBy { it.due }
    fun add(text: String, due: Long = 0, lowerVolume: Boolean = false): Boolean = synchronized(BroTasks::class.java) {
        if (text.isBlank() || items().size >= 100) return false
        val id = db.getInt("next",1000)
        val item = BroItem(id,text.trim().take(4000),due,lowerVolume)
        db.edit().putInt("next",id+1).putString("item$id",
            JSONObject().put("text",item.text).put("due",due).put("lowerVolume",lowerVolume).toString()).apply()
        if (due > 0) schedule(item)
        true
    }
    fun remove(item: BroItem) {
        db.edit().remove("item${item.id}").apply()
        alarms.cancel(alarm(item.id))
        notes.cancel(item.id)
    }
    fun schedule(item: BroItem) {
        if (item.due <= 0) return
        if (item.due > System.currentTimeMillis())
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,item.due,alarm(item.id))
        else if (allowed()) {
            val title = if (item.lowerVolume) {
                remove(item)
                val audio=ctx.getSystemService(AudioManager::class.java)!!
                if (System.currentTimeMillis()-item.due > 600000 || audio.isVolumeFixed ||
                    audio.mode != AudioManager.MODE_NORMAL) "Bro · Volume change skipped"
                else runCatching {
                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_LOWER,0)
                    "Bro · Volume timer finished"
                }.getOrDefault("Bro · Volume change failed")
            } else "Bro · Task ready"
            notes.notify(item.id,Notification.Builder(ctx,"bro-alert")
                .setSmallIcon(R.drawable.notification_cursor).setContentTitle(title)
                .setContentText(item.text).setVisibility(Notification.VISIBILITY_SECRET)
                .setContentIntent(open()).setAutoCancel(true).build())
        }
    }

    fun home(a: MainActivity, run: (String)->Unit) {
        val entries = items()
        val names = listOf(if (BroService.running) "Stop Hey Bro" else "Enable Hey Bro",
            "Remember a note","Schedule a task","Voice commands","Schedule media volume down") + entries.map {
            (if (it.due == 0L) "Memory" else DateFormat.getDateTimeInstance(3,3).format(Date(it.due))) +
                " · " + it.text.take(70)
        }
        fun again() = home(a,run)
        fun save(value: String, due: Long) {
            if (!add(value,due)) Toast.makeText(a,"Enter text or remove old items (limit 100)",Toast.LENGTH_LONG).show()
            again()
        }
        AlertDialog.Builder(a).setTitle("Hey Bro · On this phone").setItems(names.toTypedArray()) { _,i ->
            when (i) {
                0 -> if (BroService.running) a.stopService(Intent(a,BroService::class.java))
                    else AlertDialog.Builder(a).setTitle("Listen for Hey Bro?")
                        .setMessage("Hey Bro keeps listening until Stop, including while locked. During Skydive calls the unmuted microphone is also shared with ChatGPT. Others nearby can trigger voice commands. No recordings are saved. This uses battery. Say Hey Bro, pause for the tone, then speak English. Tap Stop in the notification to turn it off.")
                        .setPositiveButton("Enable") { _,_-> a.enableBro(true) }.setNegativeButton("Cancel",null).show()
                1,2 -> {
                    if (i == 2 && !allowed()) { a.enableBro(false); return@setItems }
                    val field = EditText(a).apply { hint = if (i==1) "Note or preference" else "Reminder or task"; maxLines=6
                        filters = arrayOf(android.text.InputFilter.LengthFilter(4000)) }
                    AlertDialog.Builder(a).setView(field).setTitle(if (i==1) "Local memory" else "Notify me to run a task")
                        .setPositiveButton(if (i==1) "Save" else "Choose time") { _,_ ->
                            val value=field.text.toString().trim()
                            if (i==1 || value.isBlank()) save(value,0)
                            else {
                                val c=java.util.Calendar.getInstance()
                                DatePickerDialog(a,{ _,y,m,d ->
                                    TimePickerDialog(a,{ _,h,min ->
                                        c.set(y,m,d,h,min,0)
                                        c.set(java.util.Calendar.MILLISECOND,0)
                                        if (c.timeInMillis>System.currentTimeMillis()) save(value,c.timeInMillis)
                                        else Toast.makeText(a,"Choose a future time",Toast.LENGTH_LONG).show()
                                    },c.get(11),c.get(12),false).show()
                                },c.get(1),c.get(2),c.get(5)).show()
                            }
                        }.setNegativeButton("Cancel",null).show()
                }
                3 -> AlertDialog.Builder(a).setTitle("Say Hey Bro, then wait for the tone")
                    .setMessage("Volume up / Volume down\nWhat time is it\nBattery level\nRemember I study Japanese\nRemind me in five minutes to study\nLock my phone / Unlock my phone\n\nUse Android authentication to unlock. Press Stop to end listening. Other speech becomes a task for review. Unlock for personal tasks. Select a note to include it in a new AI task. Timers can be delayed by Android.")
                    .setPositiveButton("Back") { _,_->again() }.show()
                4 -> {
                    if (!allowed()) { a.enableBro(false); return@setItems }
                    val minutes=listOf(1,5,15,30,60)
                    AlertDialog.Builder(a).setTitle("Lower media volume one step automatically")
                        .setItems(minutes.map { "In $it min" }.toTypedArray()) { _,index ->
                            if (!add("Lower media volume one step",System.currentTimeMillis()+minutes[index]*60000L,true))
                                Toast.makeText(a,"Remove old items first",Toast.LENGTH_LONG).show()
                            again()
                        }.setNegativeButton("Cancel",null).show()
                }
                else -> {
                    val item=entries[i-5]
                    if (item.lowerVolume) {
                        AlertDialog.Builder(a).setTitle("Volume timer").setMessage(item.text)
                            .setPositiveButton("Cancel timer") { _,_-> remove(item);again() }
                            .setNegativeButton("Back") { _,_->again() }.show()
                        return@setItems
                    }
                    val field=EditText(a).apply { setText(item.text);setSelection(length());maxLines=8
                        filters=arrayOf(android.text.InputFilter.LengthFilter(8192)) }
                    AlertDialog.Builder(a).setTitle("Review before sending to Skydive").setView(field)
                        .setMessage("Edit or add instructions. Only this text will be sent when you approve screen sharing.")
                        .setPositiveButton("Run") { _,_-> field.text.toString().trim().takeIf { it.isNotEmpty() }?.let(run) }
                        .setNegativeButton("Back") { _,_->again() }
                        .setNeutralButton("Delete") { _,_-> remove(item);again() }.show()
                }
            }
        }.setNegativeButton("Close",null).show()
    }
}
class BroAlarm : BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) {
        val tasks=BroTasks(context)
        val id=intent.getIntExtra("id",-1)
        tasks.items().filter { it.due>0 && (id==it.id || id == -1 && it.due>System.currentTimeMillis()) }
            .forEach(tasks::schedule)
    }
}
