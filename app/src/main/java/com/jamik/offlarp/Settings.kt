package com.jamik.offlarp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val orders = listOf("По дате", "По имени", "Рандом (без повторов)", "Непросмотренные")

@Composable
fun Settings(
    dark: Boolean, onDark: (Boolean) -> Unit,
    order: Int, onOrder: (Int) -> Unit,
    sleepMinutes: Int, onSleep: (Int) -> Unit,
    limit: Int, onLimit: (Int) -> Unit,
    videosToday: Int, secondsToday: Int,
    hiddenCount: Int, onRestore: () -> Unit,
    onPickFolder: () -> Unit,
    useTelegramBot: Boolean,
    botInput: String,
    botChatFilter: String,
    botStatus: String?,
    onSaveBot: (enabled: Boolean, tokenOrLink: String, chatFilter: String) -> Unit,
    onSyncBot: () -> Unit
) {
    val cardBg = if (dark) Color(0xFF141418) else Color(0xFFF4F4F8)
    val borderCol = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)

    var linkDraft by remember(botInput) { mutableStateOf(botInput) }
    var chatDraft by remember(botChatFilter) { mutableStateOf(botChatFilter) }
    var enabledDraft by remember(useTelegramBot) { mutableStateOf(useTelegramBot) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(top = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF2B040C), Color(0xFF8A0B1D)))
                    )
                    .border(1.dp, Color(0xFFFF334B).copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(Color(0xFFFF2A4B), Color(0xFFFF8FA0)))
                        )
                )
            }
            Column {
                Text(
                    text = "Offlarp",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "By Jamiks • Офлайн-лента до 3 мин • v0.3",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF3A040E), Color(0xFF8A0B1D), Color(0xFFD3152D))
                    )
                )
                .padding(20.dp)
        ) {
            Column {
                Text(
                    text = "АКТИВНОСТЬ СЕГОДНЯ",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatBlock(value = "$videosToday", label = "Роликов просмотрено")
                    StatBlock(value = "${secondsToday / 60} мин", label = "Время в ленте")
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(cardBg)
                .border(1.dp, borderCol, RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.Send)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Telegram-бот", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            "Забирать видео (0–3 мин) из бота",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                        )
                    }
                }
                Switch(
                    checked = enabledDraft,
                    onCheckedChange = { checked ->
                        enabledDraft = checked
                        onSaveBot(checked, linkDraft, chatDraft)
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = Red)
                )
            }

            OutlinedTextField(
                value = linkDraft,
                onValueChange = { linkDraft = it },
                label = { Text("Ссылка или токен бота") },
                placeholder = { Text("123456:ABC... или ссылка на бота") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = borderCol,
                    focusedBorderColor = Red
                ),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = chatDraft,
                onValueChange = { chatDraft = it },
                label = { Text("ID или @username чата (необязательно)") },
                placeholder = { Text("Например: -1001234567890 или @my_chat") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = borderCol,
                    focusedBorderColor = Red
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        enabledDraft = true
                        onSaveBot(true, linkDraft, chatDraft)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Сохранить", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                Button(
                    onClick = {
                        enabledDraft = true
                        onSaveBot(true, linkDraft, chatDraft)
                        onSyncBot()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Red),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Забрать видео", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            if (!botStatus.isNullOrBlank()) {
                Text(
                    text = botStatus,
                    fontSize = 12.sp,
                    color = if (botStatus.startsWith("Ошибка")) Color(0xFFFF5A6E) else Color(0xFF6EE7B7)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(cardBg)
                .border(1.dp, borderCol, RoundedCornerShape(22.dp))
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.DarkMode)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Тёмная тема", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(
                            "Глубокий AMOLED-чёрный",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                        )
                    }
                }
                Switch(
                    checked = dark,
                    onCheckedChange = onDark,
                    colors = SwitchDefaults.colors(checkedTrackColor = Red)
                )
            }

            HorizontalDivider(color = borderCol)

            SettingRow(
                icon = Icons.Rounded.FolderOpen,
                title = "Папка с видео",
                subtitle = "Выбрать каталог (фильтр от 0 до 3 мин)",
                value = "Выбрать",
                onClick = onPickFolder
            )

            HorizontalDivider(color = borderCol)

            SettingRow(
                icon = Icons.Rounded.Sort,
                title = "Порядок ленты",
                subtitle = "Сортировка или рандом без повторов",
                value = orders[order.coerceIn(0, 3)],
                onClick = { onOrder((order + 1) % orders.size) }
            )

            HorizontalDivider(color = borderCol)

            SettingRow(
                icon = Icons.Rounded.AccessTime,
                title = "Таймер сна",
                subtitle = "Остановить ленту через заданное время",
                value = if (sleepMinutes == 0) "Выкл" else "$sleepMinutes мин",
                active = sleepMinutes > 0,
                onClick = { onSleep(next(sleepMinutes, listOf(0, 15, 30, 60))) }
            )

            HorizontalDivider(color = borderCol)

            SettingRow(
                icon = Icons.Rounded.HourglassBottom,
                title = "Дневной лимит",
                subtitle = "Контроль времени просмотра в день",
                value = if (limit == 0) "Выкл" else "$limit мин",
                active = limit > 0,
                onClick = { onLimit(next(limit, listOf(0, 30, 60, 120))) }
            )
        }

        if (hiddenCount > 0) {
            OutlinedButton(
                onClick = onRestore,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Red),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Вернуть скрытые видео ($hiddenCount)", fontWeight = FontWeight.SemiBold)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "By Jamiks",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f)
            )
        }
    }
}

@Composable
private fun StatBlock(value: String, label: String) {
    Column {
        Text(text = value, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Text(text = label, color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
    }
}

@Composable
private fun IconBadge(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Red.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Red, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    value: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            IconBadge(icon)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(
                    subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            color = if (active) Color.White else Red,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (active) Red else Red.copy(alpha = 0.12f))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

private fun next(current: Int, options: List<Int>) = options[(options.indexOf(current) + 1) % options.size]
