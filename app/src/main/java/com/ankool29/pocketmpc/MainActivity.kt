package com.ankool29.pocketmpc

import android.os.Bundle
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.lifecycleScope
import com.ankool29.pocketmpc.audio.Moteur
import com.ankool29.pocketmpc.modele.Projet
import com.ankool29.pocketmpc.ui.Application
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var projet: Projet

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        projet = Projet(applicationContext)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFFF7A1A), secondary = Color(0xFF4FC3F7))) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF1A1A1D)) { Application(projet) }
            }
        }
        lifecycleScope.launch { projet.ouvrir() }
    }

    override fun onStart() {
        super.onStart()
        Moteur.demarrer()
    }

    /** Pas d'attente de l'image suivante pour les doigts posés : les pads partent tout de suite. */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN || ev.actionMasked == MotionEvent.ACTION_POINTER_DOWN) window.decorView.requestUnbufferedDispatch(ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun onStop() {
        projet.enregistrer()
        Moteur.arreterLecture()
        Moteur.definirEnregistrement(false)
        Moteur.arreter()
        super.onStop()
    }
}
