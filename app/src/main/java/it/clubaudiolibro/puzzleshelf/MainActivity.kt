package it.clubaudiolibro.puzzleshelf

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import it.clubaudiolibro.puzzleshelf.data.Store
import it.clubaudiolibro.puzzleshelf.ui.AppRoot
import it.clubaudiolibro.puzzleshelf.ui.LineaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // lo stile Linea è solo chiaro: icone scure nelle barre anche con il tema scuro del telefono
        val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent { LineaTheme { AppRoot(Store.get(this)) } }
    }

    override fun onStop() {
        super.onStop()
        Store.get(this).save()
    }
}
