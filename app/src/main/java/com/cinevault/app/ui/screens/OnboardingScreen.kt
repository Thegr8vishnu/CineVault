package com.cinevault.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinevault.app.ui.theme.Accent
import com.cinevault.app.ui.theme.Bg
import com.cinevault.app.ui.theme.Surface2
import com.cinevault.app.ui.theme.TextSec

@Composable
fun OnboardingScreen(
    permissionDenied: Boolean,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickFolder: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF16241C), Bg, Bg))
        )
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.size(92.dp).clip(CircleShape).background(Color(0xFF101714)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Accent, modifier = Modifier.size(52.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text("CineVault", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
            Text(
                "Your local videos, organised into a beautiful library",
                color = TextSec, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(26.dp))
            FeatureRow(Icons.Filled.VideoLibrary, "Finds your videos", "Scans Movies, Downloads and folders you add.")
            FeatureRow(Icons.Filled.Star, "TMDB metadata", "Posters, plots, cast, ratings — fetched with your free TMDB key.")
            FeatureRow(Icons.Filled.PlayArrow, "Cinema player", "Touch gestures, subtitles, audio tracks, speed and PiP.")
            Spacer(Modifier.height(28.dp))
            if (permissionDenied) {
                Text(
                    "Permission was denied. CineVault needs access to your videos to build the library — you can allow it in system Settings, or pick a folder instead.",
                    color = Color(0xFFF5C518), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(27.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
                ) { Text("Open app settings", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(10.dp))
            } else {
                Button(
                    onClick = onAllow,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(27.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
                ) { Text("Allow access to videos", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(14.dp))
            }
            OutlinedButton(
                onClick = onPickFolder,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(25.dp),
            ) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = Accent)
                Spacer(Modifier.height(0.dp))
                Text("  Pick a folder instead", color = Color.White)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "No files are uploaded. TMDB lookups send only file names + year.",
                color = TextSec, fontSize = 12.sp, textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun FeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 7.dp)
            .clip(RoundedCornerShape(16.dp)).background(Surface2.copy(alpha = 0.7f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Accent, modifier = Modifier.size(26.dp))
        Column {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextSec, style = MaterialTheme.typography.bodySmall)
        }
    }
}
