package tools.senko.opencord.ui

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.LocalAbsoluteTonalElevation
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import tools.senko.opencord.db.database.AccountDatabase
import tools.senko.opencord.ui.navigation.LoginDestination
import tools.senko.opencord.ui.navigation.back
import tools.senko.opencord.ui.screens.login.LoginLandingScreen
import tools.senko.opencord.ui.screens.login.LoginScreen
import tools.senko.opencord.ui.theme.OpenCordTheme
import tools.senko.opencord.ui.util.SystemBarsControl
import dev.olshevski.navigation.reimagined.AnimatedNavHost
import dev.olshevski.navigation.reimagined.navigate
import dev.olshevski.navigation.reimagined.rememberNavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.core.parameter.parametersOf

class LoginActivity : AppCompatActivity() {
    private val scope = MainScope()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        scope.launch(Dispatchers.IO) {
            // Preload modules
            get<AccountDatabase>()
        }

        setContent {
            val nav = rememberNavController<LoginDestination>(startDestination = LoginDestination.Landing)

            BackHandler { nav.back(this@LoginActivity) }

            OpenCordTheme {
                SystemBarsControl()

                CompositionLocalProvider(LocalAbsoluteTonalElevation provides 1.dp) {
                    AnimatedNavHost(
                        controller = nav,
                        emptyBackstackPlaceholder = { nav.navigate(LoginDestination.Landing) },
                        transitionSpec = { _, from, to ->
                            when {
                                from == LoginDestination.Landing && to == LoginDestination.Login -> {
                                    slideIntoContainer(
                                        towards = AnimatedContentTransitionScope.SlideDirection.Start,
                                        initialOffset = { it },
                                    ) togetherWith fadeOut() + slideOutOfContainer(
                                        towards = AnimatedContentTransitionScope.SlideDirection.Start,
                                        targetOffset = { it / 3 },
                                    )
                                }
                                from == LoginDestination.Login && to == LoginDestination.Landing -> {
                                    fadeIn() + slideIntoContainer(
                                        towards = AnimatedContentTransitionScope.SlideDirection.End,
                                        initialOffset = { it / 3 },
                                    ) togetherWith slideOutOfContainer(
                                        towards = AnimatedContentTransitionScope.SlideDirection.End,
                                        targetOffset = { it },
                                    )
                                }
                                else -> fadeIn() togetherWith fadeOut()
                            }
                        },
                    ) { dest ->
                        val uriHandler = LocalUriHandler.current

                        when (dest) {
                            LoginDestination.Login -> LoginScreen(
                                onBackClick = { nav.back(this@LoginActivity) },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .imePadding(),
                            )

                            LoginDestination.Landing -> LoginLandingScreen(
                                onLoginClick = { nav.navigate(LoginDestination.Login) },
                                onRegisterClick = {
                                    uriHandler.openUri("https://discord.com/register")
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .imePadding(),
                            )
                        }
                    }
                }
            }
        }
    }
}
