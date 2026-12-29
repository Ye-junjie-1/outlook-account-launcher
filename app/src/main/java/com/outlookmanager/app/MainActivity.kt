package com.outlookmanager.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.outlookmanager.app.ui.HomeScreen
import com.outlookmanager.app.ui.HomeViewModel
import com.outlookmanager.app.ui.MailboxScreen
import com.outlookmanager.app.ui.theme.OutlookManagerTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OutlookManagerTheme {
                AppRoot()
            }
        }
    }
}

/**
 * 根导航：只有两个页面——账号列表（首页）与某个账号的独立邮箱页。
 * 不做网格、不做卡片、不做侧边抽屉；点账号即进入它自己的 WebView Profile。
 */
@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val app = context.applicationContext as OutlookManagerApp
    val homeViewModel: HomeViewModel = viewModel(
        factory = viewModelFactory { initializer { HomeViewModel(app) } }
    )
    val accounts by homeViewModel.accounts.collectAsStateWithLifecycle()
    var openAccountId by rememberSaveable { mutableStateOf(-1L) }

    val opened = accounts.firstOrNull { it.id == openAccountId && openAccountId >= 0L }
    if (opened != null) {
        MailboxScreen(
            account = opened,
            onBack = { openAccountId = -1L }
        )
    } else {
        HomeScreen(
            viewModel = homeViewModel,
            onOpenAccount = { openAccountId = it.id }
        )
    }
}