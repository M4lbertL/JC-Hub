package com.jc.hub
import com.jc.hub.ui.pluginHubIntent

import android.accessibilityservice.*
import android.app.KeyguardManager
import android.content.*
import android.graphics.Path
import android.graphics.RectF
import android.os.*
import android.view.*
import android.view.accessibility.AccessibilityEvent
import android.widget.*
import com.jc.hub.model.ScrollPolicy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import java.lang.ref.WeakReference

/** Explicit click support keeps touch dragging compatible with accessibility click actions. */
private class ScrollDragHandle(context: Context) : ImageView(context) {
    override fun performClick(): Boolean {super.performClick();return true}
}

/** No node, source, text, window-content, screenshot or network access. In-memory session only. */
class AutoScrollService : AccessibilityService() {
    companion object {
        private var reference by mutableStateOf(WeakReference<AutoScrollService>(null))
        var connected: AutoScrollService?
            get()=reference.get()
            private set(value) {reference=WeakReference(value)}
    }
    private val handler=Handler(Looper.getMainLooper())
    private var target: String?=null
    private var foreground: String?=null
    private var direction="Down"
    private var rate=60
    private var running=false
    fun isScrolling()=running
    private var continuation:GestureDescription.StrokeDescription?=null
    private var fingerX=0f
    private var fingerY=0f
    private var oneShot=false
    private val feedbackHandler=Handler(Looper.getMainLooper())
    private var feedbackView:TextView?=null
    private val dismissFeedback=Runnable{clearFeedback()}
    private val iconAtlas by lazy { android.graphics.BitmapFactory.decodeResource(resources,com.jc.hub.ui.R.drawable.helper_icons) }
    private fun clearFeedback(){feedbackHandler.removeCallbacks(dismissFeedback);feedbackView?.let{runCatching{wm.removeView(it)}};feedbackView=null}
    private fun showFeedback(text:String) {
        clearFeedback()
        val d=resources.displayMetrics.density
        val view=TextView(this).apply {
            this.text=text;setTextColor(android.graphics.Color.WHITE);textSize=15f;gravity=Gravity.CENTER
            setPadding((20*d).toInt(),(12*d).toInt(),(20*d).toInt(),(12*d).toInt())
            background=android.graphics.drawable.GradientDrawable().apply{setColor(0xF018202B.toInt());cornerRadius=24*d;setStroke(d.toInt().coerceAtLeast(1),0xFF355368.toInt())}
            contentDescription=text;accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val lp=WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            android.graphics.PixelFormat.TRANSLUCENT).apply{gravity=Gravity.TOP or Gravity.CENTER_HORIZONTAL;y=(80*d).toInt()}
        runCatching{wm.addView(view,lp);feedbackView=view;feedbackHandler.postDelayed(dismissFeedback,1800)}
    }
    private fun report() {showFeedback("Speed: $rate ${if(options.pages) "steps/min" else "dp/s"} • $direction")}
    private fun releaseFinger() {
        val previous=continuation?:return
        continuation=null
        val path=Path().apply{moveTo(fingerX,fingerY);lineTo(fingerX+.01f,fingerY)}
        runCatching{dispatchGesture(GestureDescription.Builder().addStroke(previous.continueStroke(path,0,1,false)).build(),null,handler)}
    }
    private var tucked=false
    private val options by lazy { ScrollOptions(this) }
    private var generation=0
    private var started=0L
    private var panel: View?=null
    private var status: TextView?=null
    private lateinit var wm: WindowManager
    private var params: WindowManager.LayoutParams?=null
    private var message="Paused • choose a target in JC Hub"
    var shortcutAvailable by mutableStateOf(false); private set
    private val shortcut=object : AccessibilityButtonController.AccessibilityButtonCallback() {
        override fun onClicked(controller: AccessibilityButtonController) {if(panel==null)showControls() else hideControls()}
        override fun onAvailabilityChanged(controller: AccessibilityButtonController,available: Boolean) {shortcutAvailable=available}
    }
    private val screenOff=object : BroadcastReceiver() {
        override fun onReceive(context: Context?,intent: Intent?) { stop("Stopped • screen turned off",clearTarget=true);hideControls() }
    }
    override fun onServiceConnected() {
        super.onServiceConnected()
        wm=getSystemService(WindowManager::class.java)
        connected=this
        // Enabling or reconnecting never shows a panel or begins a session.
        target=null;foreground=null;running=false
        shortcutAvailable=accessibilityButtonController.isAccessibilityButtonAvailable
        accessibilityButtonController.registerAccessibilityButtonCallback(shortcut)
        if(Build.VERSION.SDK_INT>=33) registerReceiver(screenOff,IntentFilter(Intent.ACTION_SCREEN_OFF),Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(screenOff,IntentFilter(Intent.ACTION_SCREEN_OFF))
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if(event?.eventType!=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)return
        val pkg=event.packageName?.toString()
        // Own overlay controls do not change the foreground target. MainActivity.onResume
        // separately marks all JC Hub screens excluded before their UI is usable.
        if(pkg==packageName)return
        if(pkg==HUB_PACKAGE){enteredHub();return}
        foreground=pkg
        if(!allowed()) stop("Paused • phone is locked or inactive")
    }
    fun enteredHub() {foreground=packageName;stop("Paused • JC Hub is excluded")}
    fun configure(packageName: String,direction: String,rate: Int) {
        require(!ScrollPolicy.excluded(packageName,this.packageName))
        ScrollPolicy.path(direction);require(rate>=10)
        stop("Paused • open selected app, then tap Start")
        target=packageName;this.direction=direction;this.rate=rate
    }
    private fun allowed()= foreground!=null && foreground!=packageName && foreground!=HUB_PACKAGE &&
        !getSystemService(KeyguardManager::class.java).isKeyguardLocked &&
        getSystemService(PowerManager::class.java).isInteractive
    private fun say(text: String) {message=text;status?.text=text}
    private fun stop(text: String,clearTarget: Boolean=false) {
        running=false;generation++;handler.removeCallbacksAndMessages(null);releaseFinger()
        if(clearTarget)target=null
        say(text)
    }
    private fun start(single:Boolean=false) {
        if(!allowed()) {stop("Paused • leave JC Hub first");return}
        stop("Starting")
        oneShot=single
        running=true;started=SystemClock.elapsedRealtime()
        val token=generation
        say("$direction • $rate");report()
        tucked=true;renderControls()
        step(token)
    }
    private fun step(token: Int) {
        if(!running||token!=generation)return
        if(!allowed()||(options.timeout>0 && SystemClock.elapsedRealtime()-started>=options.timeout.coerceAtMost(1800)*1000L)) {
            stop("Stopped • app, lock or session safety limit");return
        }
        if(!options.pages&&!oneShot){smoothStep(token);return}
        val metrics=resources.displayMetrics
        val p=ScrollPolicy.path(direction)
        val x1=(if(direction in listOf("Up","Down")) options.area else p[0])*metrics.widthPixels;val y1=p[1]*metrics.heightPixels
        val x2=(if(direction in listOf("Up","Down")) options.area else p[2])*metrics.widthPixels;val y2=p[3]*metrics.heightPixels
        val overlay=panel
        if(overlay!=null) {
            val location=IntArray(2);overlay.getLocationOnScreen(location)
            val box=RectF(location[0].toFloat(),location[1].toFloat(),(location[0]+overlay.width).toFloat(),(location[1]+overlay.height).toFloat())
            val pathBox=RectF(minOf(x1,x2)-16,minOf(y1,y2)-16,maxOf(x1,x2)+16,maxOf(y1,y2)+16)
            if(RectF.intersects(box,pathBox)) {stop("Paused • move panel away from screen center");return}
        }
        val path=Path().apply {moveTo(x1,y1);lineTo(x2,y2)}
        val interval=ScrollPolicy.intervalMs(rate)
        val duration=minOf(150L,interval).coerceAtLeast(1L)
        val gesture=GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path,0,duration)).build()
        val accepted=runCatching {dispatchGesture(gesture,object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                if(running&&generation==token) {if(oneShot){stop("Paused");tucked=false;renderControls()}else handler.postDelayed({step(token)},maxOf(0L,interval-duration)+options.delay*1000L)}
            }
            override fun onCancelled(gestureDescription: GestureDescription?) {
                if(generation==token)stop("Paused • gesture interrupted")
            }
        },handler)}.getOrDefault(false)
        if(!accepted)stop("Paused • gestures unavailable in this app")
    }
    private fun smoothStep(token:Int) {
        val metrics=resources.displayMetrics
        val p=ScrollPolicy.path(direction)
        val vertical=direction=="Up"||direction=="Down"
        val x0=if(vertical)options.area*metrics.widthPixels else p[0]*metrics.widthPixels
        val y0=p[1]*metrics.heightPixels
        val endX=if(vertical)x0 else p[2]*metrics.widthPixels
        val endY=p[3]*metrics.heightPixels
        if(continuation==null){fingerX=x0;fingerY=y0}
        val packet=smoothPacket(continuation,fingerX,fingerY,x0,y0,endX,endY,rate.toDouble()*metrics.density)
        fingerX=packet.x;fingerY=packet.y;continuation=packet.tail
        val accepted=runCatching{dispatchGesture(packet.gesture,object:GestureResultCallback(){
            override fun onCompleted(gestureDescription:GestureDescription?){if(running&&generation==token)step(token)}
            override fun onCancelled(gestureDescription:GestureDescription?){if(generation==token){continuation=null;stop("Paused • gesture interrupted")}}
        },handler)}.getOrDefault(false)
        if(!accepted){continuation=null;stop("Paused • gestures unavailable")}
    }
    fun refreshOptions() {
        rate=options.rate;direction=options.direction
        if(panel!=null)renderControls()
    }
    fun showControls() {
        rate=options.rate;direction=options.direction
        stop("Paused • tap Play outside JC Hub")
        tucked=false;renderControls()
    }
    private fun renderControls() {
        panel?.let {runCatching {wm.removeView(it)}}
        val density=resources.displayMetrics.density
        fun dp(n:Int)=(n*density).toInt()
        val extent=if(tucked)HelperDimensions.bubble(options) else HelperDimensions.button(options)
        val inset=HelperDimensions.inset(options)
        val padding=HelperDimensions.padding(options)
        val layout=LinearLayout(this).apply {
            orientation=if(options.horizontal&&!tucked)LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            setPadding(dp(padding),dp(padding),dp(padding),dp(padding));alpha=options.opacity.coerceIn(.35f,1f)
            background=android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(0xFF18212B.toInt(),0xFF0C1119.toInt())).apply {cornerRadius=dp((extent+padding*2)/2).toFloat();setStroke(dp(1),0xFF354754.toInt())}
            elevation=dp((extent/10).coerceAtLeast(2)).toFloat()
        }
        fun button(id:String,action:()->Unit) {
            layout.addView(ImageButton(this).apply {
                setImageDrawable(HelperIconDrawable(iconAtlas,HelperButtons.icon(id)));scaleType=ImageView.ScaleType.FIT_CENTER
                contentDescription=HelperButtons.label(id)
                minimumWidth=0;minimumHeight=0;setPadding(dp(inset),dp(inset),dp(inset),dp(inset))
                background=android.graphics.drawable.StateListDrawable().apply {
                    addState(intArrayOf(android.R.attr.state_pressed),android.graphics.drawable.GradientDrawable().apply{setColor(0xFF29414F.toInt());cornerRadius=dp(14).toFloat()})
                    addState(intArrayOf(),android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
                }
                layoutParams=LinearLayout.LayoutParams(dp(extent),dp(extent))
                setOnClickListener {action()}
            })
        }
        val lp=WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            android.graphics.PixelFormat.TRANSLUCENT).apply {gravity=Gravity.TOP or Gravity.LEFT;x=params?.x?:options.x;y=params?.y?:options.y}
        val handle=ScrollDragHandle(this).apply {setImageDrawable(HelperIconDrawable(iconAtlas,if(tucked)9 else 11));setPadding(dp(4),dp(4),dp(4),dp(4));contentDescription=if(tucked)"Pause and expand helper" else "Drag helper";scaleType=ImageView.ScaleType.FIT_CENTER;layoutParams=LinearLayout.LayoutParams(dp(extent),dp(extent))
            setOnClickListener {stop("Paused");tucked=false;renderControls()}}
        layout.addView(handle)
        if(!tucked) {
            status=null
            options.activeButtons().forEach {id->button(id) {
                when(id) {
                    "play"->start()
                    "up","down"->{stop("Paused");direction=if(id=="up")"Up" else "Down";options.direction=direction;report();renderControls()}
                    "jump"->start(true)
                    "minus","plus"->{rate=(rate.toLong()+if(id=="plus")10L else -10L).coerceIn(10L,options.maxRate.toLong()).toInt();options.rate=rate;report()}
                    "behavior"->{stop("Paused");options.pages=!options.pages;rate=options.rate;showFeedback(if(options.pages)"Mode: Step-by-step" else "Mode: Smooth continuous");renderControls()}
                    "settings"->{hideControls();runCatching{startActivity(pluginHubIntent("autoscroll"))}.onFailure{showFeedback("Open JC Hub to change settings")}}
                    "home"->{hideControls();runCatching{startActivity(pluginHubIntent())}.onFailure{showFeedback("Open JC Hub")}}
                    "collapse"->{stop("Paused");tucked=true;renderControls()}
                    "close"->hideControls()
                }
            }}
        }

        val shell:View=if(options.horizontal&&!tucked) HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled=false;addView(layout)
            lp.width=minOf(dp(extent*(options.activeButtons().size+1)+padding*2),resources.displayMetrics.widthPixels-dp(24))
        } else if(!tucked && dp(extent)*(options.activeButtons().size+1)+dp(padding*2)>resources.displayMetrics.heightPixels-dp(96)) ScrollView(this).apply {
            isVerticalScrollBarEnabled=false;addView(layout);lp.height=resources.displayMetrics.heightPixels-dp(96)
        } else layout
        var downX=0f;var downY=0f;var ix=0;var iy=0;var moved=false
        handle.setOnTouchListener {_,event->
            when(event.actionMasked) {
                MotionEvent.ACTION_DOWN->{downX=event.rawX;downY=event.rawY;ix=lp.x;iy=lp.y;moved=false;true}
                MotionEvent.ACTION_MOVE->{
                    if(kotlin.math.abs(event.rawX-downX)+kotlin.math.abs(event.rawY-downY)>dp(6))moved=true
                    lp.x=(ix+event.rawX-downX).toInt().coerceIn(0,maxOf(0,resources.displayMetrics.widthPixels-shell.width))
                    lp.y=(iy+event.rawY-downY).toInt().coerceIn(dp(24),maxOf(dp(24),resources.displayMetrics.heightPixels-shell.height-dp(24)))
                    runCatching {wm.updateViewLayout(shell,lp)};true
                }
                MotionEvent.ACTION_UP->{options.position(lp.x,lp.y);if(!moved)handle.performClick();true}
                else->false
            }
        }
        runCatching {wm.addView(shell,lp);panel=shell;params=lp;shell.post {
            if(panel===shell){lp.x=lp.x.coerceIn(0,maxOf(0,resources.displayMetrics.widthPixels-shell.width));lp.y=lp.y.coerceIn(dp(24),maxOf(dp(24),resources.displayMetrics.heightPixels-shell.height-dp(24)));runCatching{wm.updateViewLayout(shell,lp)}}
        }}.onFailure{panel=null}
    }
    fun hideControls() {
        clearFeedback()
        stop("Paused • controls hidden")
        panel?.let {runCatching {wm.removeView(it)}}
        panel=null;status=null;params=null
    }
    override fun onInterrupt() {stop("Stopped • service interrupted",clearTarget=true);hideControls()}
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val visible=panel!=null
        hideControls()
        if(visible)showControls()
    }
    override fun onDestroy() {
        stop("Stopped",clearTarget=true);hideControls()
        runCatching {unregisterReceiver(screenOff)}
        runCatching {accessibilityButtonController.unregisterAccessibilityButtonCallback(shortcut)}
        connected=null;super.onDestroy()
    }
}
