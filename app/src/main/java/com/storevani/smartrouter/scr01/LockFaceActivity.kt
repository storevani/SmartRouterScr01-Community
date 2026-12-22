package com.storevani.smartrouter.scr01

import android.app.KeyguardManager
import android.os.Bundle
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*

/** A clock, never an authentication provider. Only Android handles the unlock request. */
class LockFaceActivity : ComponentActivity() {
    private var requested=false
    private fun swipeUp() {
        if (requested || isFinishing) return
        val keyguard=getSystemService(KeyguardManager::class.java)
        if(!keyguard.isKeyguardLocked) { finish(); return }
        requested=true
        runCatching {
            keyguard.requestDismissKeyguard(this,object:KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { finish() }
                override fun onDismissError() { finish() }
                override fun onDismissCancelled() { requested=false }
            })
        }.onFailure { finish() }
    }

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        if (!getSharedPreferences("screen",MODE_PRIVATE).getBoolean("lock_face",false)) {
            finish()
            return
        }
        val mode=getSharedPreferences("ui",MODE_PRIVATE).getInt("theme",0).coerceIn(themeNames.indices)
        window.setDecorFitsSystemWindows(false)
        setContent {
            val now=rememberRouterClock(applicationContext,lifecycle)
            val night=darkTheme(mode,isSystemInDarkTheme())
            val image by produceState<android.graphics.Bitmap?>(null,night) {
                value=withContext(Dispatchers.Default) {
                    runCatching { lockBackdrop(applicationContext,mode,night) }.getOrNull()
                }
                if(value==null) finish()
            }
            BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xff071628)).semantics {
                onClick("Yêu cầu Android mở khóa") { swipeUp();true }
            }.pointerInput(Unit) {
                var distance=0f
                detectVerticalDragGestures(onDragStart={distance=0f},onDragEnd={
                    if(distance < -64.dp.toPx()) swipeUp()
                }) { _,dy -> distance+=dy }
            }) {
                val wide=maxWidth>maxHeight
                image?.let {
                    if(wide) {
                        Image(it.asImageBitmap(),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop,alpha=.23f)
                        LockPreview(it,now.value,Modifier.align(Alignment.Center).fillMaxHeight().aspectRatio(720f/1480f))
                    } else LockPreview(it,now.value,Modifier.fillMaxSize())
                }
                Column(Modifier.align(Alignment.BottomCenter).padding(bottom=if(wide) 8.dp else 38.dp),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    Canvas(Modifier.size(24.dp)) {
                        val center=size.width/2
                        for(i in 0..1) {
                            val y=(5+7*i).dp.toPx()
                            for(sign in listOf(-1,1)) drawLine(Color.White.copy(if(i==0)1f else .58f),
                                androidx.compose.ui.geometry.Offset(center,y),
                                androidx.compose.ui.geometry.Offset(center+sign*8.dp.toPx(),y+6.dp.toPx()),
                                1.7.dp.toPx(),cap=androidx.compose.ui.graphics.StrokeCap.Round)
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    Text("Vuốt lên để mở khóa",fontSize=15.sp,color=Color.White)
                    Spacer(Modifier.height(18.dp))
                    Box(Modifier.size(65.dp,3.dp).background(Color.White.copy(.72f),CircleShape))
                }
            }
        }
        window.decorView.post {
            if (!isFinishing && !isDestroyed) window.decorView.windowInsetsController?.let {
                it.systemBarsBehavior=WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                it.hide(WindowInsets.Type.systemBars())
            }
        }
    }
}
