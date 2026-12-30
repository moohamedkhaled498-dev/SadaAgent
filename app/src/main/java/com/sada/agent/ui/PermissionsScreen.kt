package com.sada.agent.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sada.agent.ui.theme.SadaColors

data class PermissionItem(
    val id: String,
    val title: String,
    val description: String,
    val granted: Boolean,
    val requiredFor: String,
    val onGrant: () -> Unit
)

@Composable
fun PermissionsScreen(items: List<PermissionItem>) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SadaColors.Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(
                    "الصلاحيات المطلوبة",
                    color = SadaColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    "فعّل الصلاحيات عشان الأوامر والروتين ورؤية الشاشة والنداء الصوتي يشتغلوا بدون توقف.",
                    color = SadaColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        items(items, key = { it.id }) { item ->
            Card(
                colors = CardDefaults.cardColors(containerColor = SadaColors.Surface),
                border = BorderStroke(
                    1.dp,
                    if (item.granted) SadaColors.Success.copy(0.45f) else SadaColors.Border
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                item.title,
                                color = SadaColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Surface(
                                color = if (item.granted) SadaColors.Success.copy(0.18f) else SadaColors.Warning.copy(0.16f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    if (item.granted) "مفعّلة" else "مطلوبة",
                                    color = if (item.granted) SadaColors.Success else SadaColors.Warning,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(item.description, color = SadaColors.TextSecondary, fontSize = 12.sp)
                        Spacer(Modifier.height(2.dp))
                        Text("مهمة لـ: ${item.requiredFor}", color = SadaColors.Primary, fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = item.onGrant,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (item.granted) SadaColors.SurfaceHigh else SadaColors.Primary,
                            contentColor = if (item.granted) SadaColors.TextPrimary else Color(0xFF042F2E)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(if (item.granted) "إدارة" else "تفعيل", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
