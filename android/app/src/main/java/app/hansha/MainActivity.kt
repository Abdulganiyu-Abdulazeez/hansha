package app.hansha

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.format.DateUtils
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.CheckBox
import android.widget.RadioGroup
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

/**
 * Opens on the reflection that is on the home screen right now (same layout, same clock),
 * then the preferences. After the first preference is set, it offers to pin the card.
 */
class MainActivity : Activity() {

    private lateinit var store: Store
    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private var shownIndex = -1
    private var shownKinds: Set<Kind> = emptySet()

    private val boxes by lazy {
        mapOf(
            Kind.BIBLE to findViewById<CheckBox>(R.id.opt_bible),
            Kind.QURAN to findViewById<CheckBox>(R.id.opt_quran),
            Kind.QUOTE to findViewById<CheckBox>(R.id.opt_quotes),
            Kind.ADAGE to findViewById<CheckBox>(R.id.opt_adages),
        )
    }

    /** Ticks every second: updates the countdown and turns the card at each 2-minute boundary. */
    private val ticker = object : Runnable {
        override fun run() {
            syncCurrent(animate = true)
            updateCountdown()
            main.postDelayed(this, 1000 - System.currentTimeMillis() % 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        store = Store(this)

        // Only one / All / Custom
        val modeIds = mapOf(Mode.ONE to R.id.mode_one, Mode.ALL to R.id.mode_all, Mode.CUSTOM to R.id.mode_custom)
        val group = findViewById<RadioGroup>(R.id.mode)
        group.check(modeIds.getValue(store.mode))
        renderBoxes()
        group.setOnCheckedChangeListener { _, id ->
            val mode = modeIds.entries.first { it.value == id }.key
            if (mode == store.mode) return@setOnCheckedChangeListener
            store.mode = mode
            if (mode == Mode.ONE) store.selected = store.kinds // keep just the first ticked kind
            renderBoxes()
            onPreferenceSet()
        }

        boxes.forEach { (kind, box) ->
            box.setOnClickListener {
                when (store.mode) {
                    Mode.ALL -> return@setOnClickListener
                    Mode.ONE -> store.selected = setOf(kind)
                    Mode.CUSTOM -> {
                        val next = boxes.filterValues { it.isChecked }.keys
                        if (next.isEmpty()) Toast.makeText(this, R.string.need_one, Toast.LENGTH_SHORT).show()
                        else store.selected = next
                    }
                }
                renderBoxes()
                onPreferenceSet()
            }
        }

        findViewById<Switch>(R.id.opt_arabic).apply {
            isChecked = store.showArabic
            setOnCheckedChangeListener { _, on ->
                store.showArabic = on
                ReflectionWidget.refreshAll(this@MainActivity)
                syncCurrent(animate = false, force = true)
            }
        }

        findViewById<Button>(R.id.btn_pin).setOnClickListener { pinWidget() }
        findViewById<Button>(R.id.btn_refresh).setOnClickListener { refresh(thenOfferPin = false) }

        RefreshWorker.schedule(this)
        if (store.updatedAt == 0L) refresh(thenOfferPin = false)
        syncCurrent(animate = false, force = true)
        updateStatus()
        if (savedInstanceState == null) playEntrance()
    }

    override fun onResume() {
        super.onResume()
        updatePinButton()
        syncCurrent(animate = false)
        main.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        main.removeCallbacks(ticker)
    }

    /** The user changed what to show: refresh content, update the card, and on first setup offer to pin it. */
    private fun onPreferenceSet() {
        ReflectionWidget.refreshAll(this)
        syncCurrent(animate = true, force = true)
        refresh(thenOfferPin = !store.pinOffered && !hasWidget())
    }

    /** Tick boxes to match the mode: All ticks and locks everything, Only one behaves like a radio list. */
    private fun renderBoxes() {
        val active = store.kinds
        boxes.forEach { (kind, box) ->
            box.isChecked = kind in active
            box.isEnabled = store.mode != Mode.ALL
            box.alpha = if (store.mode == Mode.ALL) 0.55f else 1f
        }
        findViewById<TextView>(R.id.mode_hint).setText(
            when (store.mode) {
                Mode.ONE -> R.string.mode_one_hint
                Mode.ALL -> R.string.mode_all_hint
                Mode.CUSTOM -> R.string.mode_custom_hint
            }
        )
    }

    private fun refresh(thenOfferPin: Boolean) {
        val status = findViewById<TextView>(R.id.status)
        status.setText(R.string.syncing)
        io.execute {
            val fresh = Sources.fetch(store.kinds)
            main.post {
                if (isFinishing) return@post
                if (fresh.isEmpty()) {
                    status.setText(R.string.sync_failed)
                } else {
                    store.savePool(fresh)
                    ReflectionWidget.refreshAll(this)
                    syncCurrent(animate = true, force = true)
                    updateStatus()
                }
                if (thenOfferPin) main.postDelayed({ offerPinOnce() }, 600)
            }
        }
    }

    private fun updateStatus() {
        val at = store.updatedAt
        val now = System.currentTimeMillis()
        val ago = if (now - at < DateUtils.MINUTE_IN_MILLIS) getString(R.string.just_now)
            else DateUtils.getRelativeTimeSpanString(at, now, DateUtils.MINUTE_IN_MILLIS)
        findViewById<TextView>(R.id.status).text = if (at == 0L) getString(R.string.not_synced) else
            getString(R.string.synced, store.pool().size, ago)
    }

    /** Show the reflection for the current 2-minute slot, the same one the home-screen card shows. */
    private fun syncCurrent(animate: Boolean, force: Boolean = false) {
        val (item, index) = store.current() ?: return
        val kinds = store.kinds
        if (!force && index == shownIndex && kinds == shownKinds) return
        shownIndex = index
        shownKinds = kinds
        val card = findViewById<View>(R.id.card_root)
        if (!animate) {
            card.animate().cancel()
            card.alpha = 1f
            card.translationX = 0f
            bind(item)
            return
        }
        val shift = 16f * resources.displayMetrics.density
        card.animate().cancel()
        card.animate().alpha(0f).translationX(-shift)
            .setDuration(220).setInterpolator(AccelerateInterpolator())
            .withEndAction {
                bind(item)
                card.translationX = shift
                card.animate().alpha(1f).translationX(0f)
                    .setDuration(420).setInterpolator(DecelerateInterpolator(2f)).start()
            }.start()
    }

    private fun bind(item: Reflection) {
        findViewById<TextView>(R.id.kind).text = item.kind.label
        findViewById<TextView>(R.id.text).text = if (item.kind == Kind.QUOTE) "“${item.text}”" else item.text
        findViewById<TextView>(R.id.source).text = "— ${item.source}"
        findViewById<TextView>(R.id.original).apply {
            val show = store.showArabic && item.original != null && item.original.length <= 220
            visibility = if (show) View.VISIBLE else View.GONE
            text = item.original
        }
    }

    /** Countdown text plus a thin green line that drains across the card until the next turn. */
    private fun updateCountdown() {
        val left = msToNextSlot()
        val secs = ((left + 999) / 1000).toInt()
        findViewById<TextView>(R.id.next_in).text =
            getString(R.string.next_in, "%d:%02d".format(secs / 60, secs % 60))
        val bar = findViewById<View>(R.id.countdown)
        bar.animate().cancel()
        bar.scaleX = left.toFloat() / ROTATE_MS
        bar.animate().scaleX(((left - 1000).coerceAtLeast(0)).toFloat() / ROTATE_MS)
            .setDuration(1000).setInterpolator(LinearInterpolator()).start()
    }

    /** Sections rise into place one after another when the screen opens. */
    private fun playEntrance() {
        val content = findViewById<ViewGroup>(R.id.content)
        val rise = 24f * resources.displayMetrics.density
        for (i in 0 until content.childCount) {
            val v = content.getChildAt(i)
            v.alpha = 0f
            v.translationY = rise
            v.animate().alpha(1f).translationY(0f)
                .setStartDelay(55L * i).setDuration(520)
                .setInterpolator(DecelerateInterpolator(2.2f)).start()
        }
    }

    private fun hasWidget(): Boolean = AppWidgetManager.getInstance(this)
        .getAppWidgetIds(ComponentName(this, ReflectionWidget::class.java)).isNotEmpty()

    private fun updatePinButton() {
        findViewById<Button>(R.id.btn_pin).setText(if (hasWidget()) R.string.btn_pin_done else R.string.btn_pin)
    }

    /** Asked automatically once, right after the user first sets their preference. */
    private fun offerPinOnce() {
        if (store.pinOffered || hasWidget() || isFinishing) return
        store.pinOffered = true
        pinWidget()
    }

    private fun pinWidget() {
        if (hasWidget()) {
            Toast.makeText(this, R.string.already_pinned, Toast.LENGTH_SHORT).show()
            return
        }
        val manager = getSystemService(AppWidgetManager::class.java)
        if (manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(ComponentName(this, ReflectionWidget::class.java), null, null)
        } else {
            Toast.makeText(this, R.string.pin_manual, Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroy() {
        io.shutdown()
        super.onDestroy()
    }
}
