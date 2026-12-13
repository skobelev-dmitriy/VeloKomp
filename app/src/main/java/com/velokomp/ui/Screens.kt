package com.velokomp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velokomp.data.DayTotal
import com.velokomp.data.Fmt
import com.velokomp.data.LiveRide
import com.velokomp.data.Praise
import com.velokomp.data.Prefs
import com.velokomp.data.Ride
import com.velokomp.data.Stats
import com.velokomp.share.ShareCard
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ru = Locale("ru")

@Composable
private fun Screen(content: @Composable () -> Unit) {
    val c = LocalVelo.current
    Box(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp),
    ) { content() }
}

@Composable
private fun TopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    val c = LocalVelo.current
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconBtn(Icons.Filled.ArrowBack, "Назад", onBack)
            Spacer(Modifier.width(8.dp))
        }
        Text(title, color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        actions()
    }
}

@Composable
private fun IconBtn(icon: ImageVector, desc: String, onClick: () -> Unit) {
    val c = LocalVelo.current
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(c.card).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = c.text) }
}

// ---------------------------------------------------------------- Home

@Composable
fun HomeScreen(
    rides: List<Ride>,
    onStart: () -> Unit,
    onOpenRide: (Long) -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
) {
    val c = LocalVelo.current
    val today = LocalDate.now()
    val day = Stats.byDay(rides)[today]
    val goal = Stats.goalFor(rides, today)
    val streak = Stats.streak(rides, today)
    val greeting = when (LocalTime.now().hour) {
        in 4..11 -> "Доброе утро"
        in 12..16 -> "Добрый день"
        in 17..22 -> "Добрый вечер"
        else -> "Доброй ночи"
    }

    Screen {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            TopBar(greeting) {
                IconBtn(Icons.Filled.DateRange, "История", onHistory)
                Spacer(Modifier.width(8.dp))
                IconBtn(Icons.Filled.Settings, "Настройки", onSettings)
            }

            Card(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Label("Сегодня")
                            MonoNumber("${Fmt.km1(day?.distanceM ?: 0.0)} км", 40.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Label("серия")
                            MonoNumber("$streak дн.", 22.sp, c.accent)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (goal != null) {
                        val p = ((day?.distanceM ?: 0.0) / goal).toFloat().coerceIn(0f, 1f)
                        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(c.track)) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(p).background(c.accent))
                        }
                        Spacer(Modifier.height(6.dp))
                        Label(
                            if (p >= 1f) "Цель +1% взята. Ты сегодня молодец!"
                            else "Цель на сегодня (+1%): ${Fmt.km1(goal)} км",
                        )
                    } else {
                        Label("Первый заезд задаст точку отсчёта. Дальше растём по +1% в день.")
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            WeekBars(Stats.week(rides, today))
            Spacer(Modifier.height(22.dp))

            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(190.dp)
                        .clip(CircleShape)
                        .background(c.accent)
                        .clickable(onClick = onStart),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("▶", color = c.onAccent, fontSize = 44.sp)
                        Text("СТАРТ", color = c.onAccent, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            if (rides.isNotEmpty()) {
                Label("Последние заезды")
                Spacer(Modifier.height(8.dp))
                rides.take(3).forEach { r ->
                    RideRow(r) { onOpenRide(r.id) }
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WeekBars(week: List<DayTotal>) {
    val c = LocalVelo.current
    val max = (week.maxOfOrNull { it.distanceM } ?: 0.0).coerceAtLeast(1.0)
    Card(Modifier.fillMaxWidth()) {
        Column {
            Label("Неделя · ${Fmt.km1(week.sumOf { it.distanceM })} км")
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().height(90.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                week.forEach { d ->
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                            val f = (d.distanceM / max).toFloat()
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(if (d.distanceM > 0) f.coerceAtLeast(0.08f) else 0.04f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (d.distanceM > 0) c.accent else c.track),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, ru),
                            color = if (d.date == LocalDate.now()) c.text else c.muted, fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RideRow(r: Ride, onClick: () -> Unit) {
    val c = LocalVelo.current
    val date = Stats.dateOf(r.startTime).format(DateTimeFormatter.ofPattern("d MMM, EE", ru))
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(ShareCard.rideTitle(r), color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Label("$date · ${Fmt.duration(r.movingMs)} · ${Fmt.kmh(r.avgMovingKmh)} км/ч")
        }
        MonoNumber("${Fmt.km1(r.distanceM)} км", 18.sp, c.accent)
    }
}

// ---------------------------------------------------------------- Ride

@Composable
fun RideScreen(s: LiveRide, onPause: () -> Unit, onResume: () -> Unit, onStop: () -> Unit) {
    val c = LocalVelo.current
    Screen {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                val (status, color) = when {
                    s.manualPause -> "ПАУЗА" to c.muted
                    s.autoPaused -> "АВТОПАУЗА" to c.muted
                    !s.hasFix -> "ИЩУ GPS…" to c.stop
                    else -> "● ЗАПИСЬ" to c.accent
                }
                Text(status, color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Label("экран не гаснет")
            }

            Label("скорость, км/ч")
            MonoNumber(Fmt.kmhFromMps(s.speedMps), 110.sp, c.accent)

            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                StatTile("дистанция, км", Fmt.km(s.distanceM), Modifier.weight(1f), 40.sp)
                StatTile("чистое время", Fmt.duration(s.movingMs), Modifier.weight(1f), 40.sp)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                StatTile("средняя", Fmt.kmh(s.avgMovingKmh), Modifier.weight(1f))
                StatTile("темп /км", Fmt.pace(s.paceSecPerKm), Modifier.weight(1f))
                StatTile("общее", Fmt.duration(s.totalMs), Modifier.weight(1f))
            }

            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().weight(1f)) {
                // key: a new ride gets a fresh map, nothing is carried over from the last one.
                androidx.compose.runtime.key(s.startTime) {
                    LiveMap(s.points, Modifier.fillMaxSize())
                }
                if (s.points.isEmpty()) {
                    Box(
                        Modifier.align(Alignment.BottomCenter).padding(12.dp)
                            .background(c.bg.copy(alpha = 0.85f), androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Label(if (s.hasFix) "Поехали! Маршрут появится на карте" else "Жду спутники. Лучше стоять на открытом месте")
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (s.manualPause) {
                    BigButton("Продолжить", c.accent, c.onAccent, Modifier.weight(1f), onClick = onResume)
                } else {
                    BigButton("Пауза", c.track, c.text, Modifier.weight(1f), onClick = onPause)
                }
                HoldButton("Держи: стоп", c.stop, c.text, Modifier.weight(1f), onDone = onStop)
            }
        }
    }
}

// ---------------------------------------------------------------- Summary

@Composable
fun SummaryScreen(ride: Ride, praise: Praise, onShare: () -> Unit, onDone: () -> Unit, onDelete: () -> Unit) {
    val c = LocalVelo.current
    val date = Stats.dateOf(ride.startTime).format(DateTimeFormatter.ofPattern("d MMMM, EEEE", ru))
    Screen {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            TopBar(ShareCard.rideTitle(ride), onBack = onDone) {
                IconBtn(Icons.Filled.Delete, "Удалить", onDelete)
            }
            Label(date)
            Spacer(Modifier.height(10.dp))
            Card(Modifier.fillMaxWidth()) {
                Column {
                    Text(praise.title, color = c.accent, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    praise.lines.forEach { Text(it, color = c.text, fontSize = 15.sp, lineHeight = 21.sp) }
                }
            }
            Spacer(Modifier.height(12.dp))
            RouteMap(ride.points, Modifier.fillMaxWidth().aspectRatio(1.1f))
            Spacer(Modifier.height(12.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row {
                        StatTile("дистанция, км", Fmt.km(ride.distanceM), Modifier.weight(1f), 30.sp)
                        StatTile("средняя, км/ч", Fmt.kmh(ride.avgMovingKmh), Modifier.weight(1f), 30.sp)
                    }
                    Row {
                        StatTile("чистое время", Fmt.duration(ride.movingMs), Modifier.weight(1f))
                        StatTile("общее время", Fmt.duration(ride.totalMs), Modifier.weight(1f))
                    }
                    Row {
                        StatTile("темп /км", Fmt.pace(ride.paceSecPerKm), Modifier.weight(1f))
                        StatTile("макс, км/ч", Fmt.kmhFromMps(ride.maxSpeedMps), Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigButton("Готово", c.track, c.text, Modifier.weight(1f), height = 64.dp, onClick = onDone)
                Box(
                    Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(24.dp)).background(c.accent)
                        .clickable(onClick = onShare),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Share, null, tint = c.onAccent)
                        Spacer(Modifier.width(8.dp))
                        Text("Поделиться", color = c.onAccent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ---------------------------------------------------------------- History

@Composable
fun HistoryScreen(rides: List<Ride>, onOpen: (Long) -> Unit, onBack: () -> Unit) {
    val byDay = Stats.byDay(rides)
    val month = byDay.values.filter { it.date.month == LocalDate.now().month && it.date.year == LocalDate.now().year }
    Screen {
        Column(Modifier.fillMaxSize()) {
            TopBar("История", onBack = onBack)
            Card(Modifier.fillMaxWidth()) {
                Row {
                    StatTile("за месяц, км", Fmt.km1(month.sumOf { it.distanceM }), Modifier.weight(1f))
                    StatTile("дней", "${month.size}", Modifier.weight(1f))
                    StatTile("всего, км", Fmt.km1(rides.sumOf { it.distanceM }), Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Grouped by day: a header with the day's total, then each ride of that day in order.
                val days = rides.groupBy { Stats.dateOf(it.startTime) }.toSortedMap(compareByDescending { it })
                days.forEach { (date, list) ->
                    val day = list.sortedBy { it.startTime }
                    item(key = "d$date") { DayHeader(date, day) }
                    day.forEachIndexed { i, r ->
                        item(key = r.id) { DayRideRow(r, i + 1, day.size) { onOpen(r.id) } }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun DayHeader(date: LocalDate, rides: List<Ride>) {
    val c = LocalVelo.current
    val today = LocalDate.now()
    val name = when (date) {
        today -> "Сегодня"
        today.minusDays(1) -> "Вчера"
        else -> date.format(DateTimeFormatter.ofPattern(if (date.year == today.year) "d MMMM, EEEE" else "d MMMM yyyy", ru))
    }
    val n = rides.size
    val word = when {
        n % 10 == 1 && n % 100 != 11 -> "заезд"
        n % 10 in 2..4 && n % 100 !in 12..14 -> "заезда"
        else -> "заездов"
    }
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(name, color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Label("$n $word · ${Fmt.duration(rides.sumOf { it.movingMs })} в движении")
        }
        MonoNumber("${Fmt.km1(rides.sumOf { it.distanceM })} км", 22.sp, c.accent)
    }
}

@Composable
private fun DayRideRow(r: Ride, index: Int, count: Int, onClick: () -> Unit) {
    val c = LocalVelo.current
    val time = java.time.Instant.ofEpochMilli(r.startTime).atZone(java.time.ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm"))
    val title = if (count > 1) "Заезд $index" else ShareCard.rideTitle(r)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Label("$time · ${Fmt.duration(r.movingMs)} · ${Fmt.kmh(r.avgMovingKmh)} км/ч")
        }
        MonoNumber("${Fmt.km1(r.distanceM)} км", 18.sp, c.text)
    }
}

// ---------------------------------------------------------------- Settings

@Composable
fun SettingsScreen(prefs: Prefs, onChange: ((Prefs) -> Prefs) -> Unit, onBack: () -> Unit) {
    val c = LocalVelo.current
    Screen {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            TopBar("Настройки", onBack = onBack)
            Label("Тема")
            Spacer(Modifier.height(8.dp))
            VeloThemes.all.forEach { t ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(18.dp))
                        .background(t.bg)
                        .border(
                            if (prefs.theme == t.id) 3.dp else 1.dp,
                            if (prefs.theme == t.id) t.accent else t.track,
                            RoundedCornerShape(18.dp),
                        )
                        .clickable { onChange { it.copy(theme = t.id) } }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(t.accent))
                    Spacer(Modifier.width(14.dp))
                    Text(t.name, color = t.text, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    Text("24,8", color = t.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(18.dp))
            ToggleRow("Автопауза", "Останавливает чистое время, когда стоишь", prefs.autoPause) { v ->
                onChange { it.copy(autoPause = v) }
            }
            ToggleRow("Похвала голосом", "В конце заезда, музыка только приглушится", prefs.voicePraise) { v ->
                onChange { it.copy(voicePraise = v) }
            }
            Spacer(Modifier.height(18.dp))
            Label("Карта: © участники OpenStreetMap")
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ToggleRow(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalVelo.current
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = c.text, fontSize = 17.sp)
                Label(sub)
            }
            Switch(
                checked = value, onCheckedChange = onChange,
                colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent),
            )
        }
    }
}
