package com.example.xiaoouou.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xiaoouou.R
import com.example.xiaoouou.ui.theme.PageBackground
import com.example.xiaoouou.ui.theme.PeachPinkDeep
import com.example.xiaoouou.ui.theme.PeachPinkLight

/**
 * 启动页。
 *
 * 布局：Logo 在上，下面依次是
 *   1. 大字「小欧欧」
 *   2. 小字「只记录，不打扰。属于小宝宝的私人时光机。」
 *   3. 落款「由 最爱小布丁 倾情打造 · 2026」
 * 三排文案整体居中，与首页 Logo（头像）居中的位置对齐。
 */
@Composable
fun SplashScreen() {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        entered = true
    }

    val logoScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.86f,
        animationSpec = tween(durationMillis = 520),
        label = "splashLogo"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 620),
        label = "splashAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                // 注意：渐变必须是完全不透明的，否则会透出底下的首页内容
                Brush.verticalGradient(
                    listOf(
                        PeachPinkLight,
                        PageBackground,
                        PageBackground
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .alpha(contentAlpha)
        ) {
            // ---------- Logo ----------
            Box(
                modifier = Modifier
                    .size(132.dp)
                    .scale(logoScale)
                    .shadow(14.dp, RoundedCornerShape(34.dp))
                    .clip(RoundedCornerShape(34.dp))
                    // 与图标自身的白底（#FBFBFB）对齐，避免出现方块色差
                    .background(Color(0xFFFBFBFB)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.mipmap.ic_launcher_foreground),
                    contentDescription = "小欧欧",
                    modifier = Modifier.size(122.dp),
                    contentScale = ContentScale.Fit
                )
            }

            Spacer(Modifier.height(22.dp))

            // ---------- 1. 大字 ----------
            Text(
                text = "小欧欧",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = PeachPinkDeep,
                letterSpacing = 1.sp
            )

            Spacer(Modifier.height(10.dp))

            // ---------- 2. 小字 ----------
            Text(
                text = "只记录，不打扰。属于小宝宝的私人时光机。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 300.dp)
            )

            Spacer(Modifier.height(30.dp))

            // ---------- 3. 落款 ----------
            Text(
                text = "由 最爱小布丁 倾情打造 · 2026",
                style = MaterialTheme.typography.labelMedium,
                color = PeachPinkDeep.copy(alpha = 0.75f),
                textAlign = TextAlign.Center
            )
        }
    }
}
