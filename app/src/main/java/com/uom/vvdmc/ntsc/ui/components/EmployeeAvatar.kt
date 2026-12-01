package com.uom.vvdmc.ntsc.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.util.ImageCompressor
import java.util.Locale

@Composable
fun EmployeeAvatar(
    employee: Employee,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(employee.profilePhotoBase64) {
        if (employee.profilePhotoBase64.isNotBlank()) {
            ImageCompressor.base64ToBitmap(employee.profilePhotoBase64)
        } else null
    }

    val initialLetter = remember(employee.name) {
        employee.name.trim().take(1).uppercase(Locale.ENGLISH).ifEmpty { "E" }
    }

    val avatarBgColor = remember(employee.name) {
        val colors = listOf(
            Color(0xFF1976D2), Color(0xFF388E3C), Color(0xFFD32F2F),
            Color(0xFF7B1FA2), Color(0xFFE65100), Color(0xFF0097A7),
            Color(0xFFC2185B), Color(0xFF512DA8), Color(0xFF00796B)
        )
        val hash = kotlin.math.abs(employee.name.hashCode())
        colors[hash % colors.size]
    }

    Surface(
        shape = CircleShape,
        color = avatarBgColor,
        modifier = modifier.size(size),
        shadowElevation = 2.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = employee.name,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = initialLetter,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.45f).sp
                )
            }
        }
    }
}
