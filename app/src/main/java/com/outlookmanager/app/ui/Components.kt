package com.outlookmanager.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.outlookmanager.app.data.LoginStatus
import com.outlookmanager.app.ui.theme.AmberBg
import com.outlookmanager.app.ui.theme.AmberFg
import com.outlookmanager.app.ui.theme.GrayBg
import com.outlookmanager.app.ui.theme.GrayFg
import com.outlookmanager.app.ui.theme.GreenBg
import com.outlookmanager.app.ui.theme.GreenFg
import com.outlookmanager.app.ui.theme.RedBg
import com.outlookmanager.app.ui.theme.RedFg

fun statusColors(status: LoginStatus): Pair<Color, Color> = when (status) {
    LoginStatus.LOGGED_IN -> GreenFg to GreenBg
    LoginStatus.NOT_LOGGED_IN -> GrayFg to GrayBg
    LoginStatus.NEED_RELOGIN -> AmberFg to AmberBg
    LoginStatus.ACCOUNT_MISMATCH -> RedFg to RedBg
}

/** 登录状态小标签：圆点 + 文字。 */
@Composable
fun StatusPill(status: LoginStatus, modifier: Modifier = Modifier) {
    val (fg, bg) = statusColors(status)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(fg)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = status.label,
            fontSize = 11.sp,
            color = fg,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.testTag("account_status")
        )
    }
}