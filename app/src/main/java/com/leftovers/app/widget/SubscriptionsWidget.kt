package com.leftovers.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.leftovers.app.LeftoversApp
import com.leftovers.app.MainActivity
import com.leftovers.app.R
import com.leftovers.app.data.RecurringItem
import com.leftovers.app.data.TxType
import com.leftovers.app.util.AppShortcuts
import com.leftovers.app.util.Money
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** One subscription on the widget: what it is, when it's next charged, and how much. */
internal data class DueRow(val name: String, val amount: String, val whenText: String, val soon: Boolean, val color: Long)

internal data class SubscriptionsState(
    /** By when they're next charged, the soonest first. */
    val rows: List<DueRow>,
    /** What they all cost a month, a yearly one as its monthly share. */
    val monthly: String,
    /** What's still to be charged this month; null when it's all paid. */
    val leftThisMonth: String?,
    val count: Int,
)

/**
 * When it's next charged, in words: Today, Tomorrow, In 3 days, then the date, with its year only when that's a year
 * or so away. One whose day has passed is Due.
 */
internal fun dueText(
    date: LocalDate,
    today: LocalDate,
    locale: Locale = Locale.getDefault(),
    context: Context? = null,
): String {
    val effectiveLocale = context?.resources?.configuration?.locales?.let {
        if (it.isEmpty) locale else it[0]
    } ?: locale
    val days = ChronoUnit.DAYS.between(today, date)
    if (context != null) {
        return when {
            days < 0 -> context.getString(R.string.wdg_sub_due)
            days == 0L -> context.getString(R.string.wdg_today)
            days == 1L -> context.getString(R.string.wdg_tomorrow)
            days < 7 -> context.getString(R.string.wdg_in_days, days.toInt())
            else -> date.format(DateTimeFormatter.ofPattern(if (date.isBefore(today.plusMonths(11))) "d MMM" else "d MMM yyyy", effectiveLocale))
        }
    }
    val es = effectiveLocale.language.equals("es", ignoreCase = true)
    return when {
        days < 0 -> if (es) "Vencido" else "Due"
        days == 0L -> if (es) "Hoy" else "Today"
        days == 1L -> if (es) "Mañana" else "Tomorrow"
        days < 7 -> if (es) "En $days días" else "In $days days"
        else -> date.format(DateTimeFormatter.ofPattern(if (date.isBefore(today.plusMonths(11))) "d MMM" else "d MMM yyyy", effectiveLocale))
    }
}

/**
 * What the widget shows (#105): the subscriptions and bills being paid (not income, not a one-off for a later day,
 * not one that's ended), the next to be charged first.
 */
internal fun subscriptionsState(
    items: List<RecurringItem>,
    today: LocalDate,
    money: Money,
    context: Context? = null,
): SubscriptionsState {
    val paying = items.filter { it.active && it.type == TxType.EXPENSE && !it.once && !it.toRecurring().isOver }
    val next = paying.map { it to it.toRecurring().nextChargeDate(today) }.sortedWith(compareBy({ it.second }, { it.first.name.lowercase() }))
    val month = java.time.YearMonth.from(today)
    // Each charge this month not paid yet, one whose day has passed included.
    val left = paying.sumOf { r -> r.toRecurring().pendingBetween(month.atDay(1), month.atEndOfMonth()).size * r.amountMinor }
    return SubscriptionsState(
        rows = next.map { (r, date) ->
            DueRow(r.name.ifBlank { r.categoryName }, money.format(r.amountMinor), dueText(date, today, context = context), ChronoUnit.DAYS.between(today, date) <= 1, r.categoryColor)
        },
        monthly = money.formatWhole(paying.sumOf { it.toRecurring().monthlyShareMinor }),
        leftThisMonth = left.takeIf { it > 0 }?.let(money::formatWhole),
        count = paying.size,
    )
}

/**
 * Home-screen widget (#105): the subscriptions next to be charged. Small, the next one; a row high, the next one
 * across; bigger, the next few with what they cost a month, and taller still, what's left to pay this month.
 */
class SubscriptionsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, SMALL_TALL, ROW, MEDIUM, LARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as LeftoversApp).container
        val s = container.settings.settings.first()
        val state = subscriptionsState(container.planning.recurring.first(), LocalDate.now(), Money(s.currencyCode, s.exactAmounts), context)
        val styles = container.settings.settings.map { it.widgetStyle }
        val first = styles.first()
        provideContent {
            val style by styles.collectAsState(first)
            Content(context, state, WidgetLook.of(style))
        }
    }

    @Composable
    private fun Content(context: Context, state: SubscriptionsState, look: WidgetLook) {
        val size = LocalSize.current
        val open = Intent(context, MainActivity::class.java)
            .putExtra(AppShortcuts.EXTRA_SCREEN, AppShortcuts.SCREEN_SUBSCRIPTIONS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        WidgetSurface(look) {
            Column(
                GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = if (size.height < MEDIUM.height) 10.dp else 16.dp)
                    .clickable(actionStartActivity(open)),
                verticalAlignment = if (size.height < MEDIUM.height || size.width < MEDIUM.width) Alignment.CenterVertically else Alignment.Top,
            ) {
                when {
                    state.rows.isEmpty() -> Empty(look, size.width >= MEDIUM.width)
                    size.height < MEDIUM.height && size.width >= MEDIUM.width -> NextAcross(state.rows.first(), look)
                    size.width < MEDIUM.width -> NextUp(state.rows, look, then = if (size.height >= SMALL_TALL.height) 2 else 0)
                    else -> Upcoming(state, look, if (size.height >= LARGE.height) 5 else 2, totals = size.height >= LARGE.height)
                }
            }
        }
    }
}

@Composable
private fun Empty(look: WidgetLook, wide: Boolean) {
    val ctx = LocalContext.current
    Text(ctx.getString(R.string.wdg_subscriptions), style = TextStyle(color = ColorProvider(look.muted), fontSize = 12.sp, fontWeight = FontWeight.Medium))
    Spacer(GlanceModifier.height(4.dp))
    Text(
        ctx.getString(if (wide) R.string.wdg_sub_none_wide else R.string.wdg_sub_none_compact),
        style = TextStyle(color = ColorProvider(look.text), fontSize = 14.sp),
        maxLines = 2,
    )
}

/** The next one, small: when, what, and how much; and, with room [then], the names of the ones after it. */
@Composable
private fun NextUp(rows: List<DueRow>, look: WidgetLook, then: Int) {
    val ctx = LocalContext.current
    val row = rows.first()
    Text(ctx.getString(R.string.wdg_sub_next_when, row.whenText), style = TextStyle(color = ColorProvider(if (row.soon) look.bar else look.muted), fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
    Spacer(GlanceModifier.height(2.dp))
    Text(row.name, style = TextStyle(color = ColorProvider(look.text), fontSize = 15.sp, fontWeight = FontWeight.Medium), maxLines = 1)
    Text(row.amount, style = TextStyle(color = ColorProvider(look.text), fontSize = 22.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    val after = rows.drop(1).take(then)
    if (after.isNotEmpty()) {
        Spacer(GlanceModifier.height(12.dp))
        Column(GlanceModifier.fillMaxWidth()) {
            after.forEachIndexed { i, r ->
                Row(GlanceModifier.fillMaxWidth().padding(top = if (i > 0) 6.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
                    Dot(r.color)
                    Spacer(GlanceModifier.width(8.dp))
                    Text(r.name, style = TextStyle(color = ColorProvider(look.text), fontSize = 13.sp), maxLines = 1, modifier = GlanceModifier.defaultWeight())
                    Text(r.whenText, style = TextStyle(color = ColorProvider(look.muted), fontSize = 12.sp), maxLines = 1)
                }
            }
        }
    }
}

/** The next one, a row high: its mark and name, when, and the amount at the end. */
@Composable
private fun NextAcross(row: DueRow, look: WidgetLook) {
    val ctx = LocalContext.current
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Dot(row.color)
        Spacer(GlanceModifier.width(10.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(ctx.getString(R.string.wdg_sub_next_when, row.whenText), style = TextStyle(color = ColorProvider(if (row.soon) look.bar else look.muted), fontSize = 11.sp, fontWeight = FontWeight.Medium), maxLines = 1)
            Text(row.name, style = TextStyle(color = ColorProvider(look.text), fontSize = 15.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        }
        Text(row.amount, style = TextStyle(color = ColorProvider(look.text), fontSize = 18.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    }
}

/** The next few, under what they all cost a month; and, with [totals], what's still to pay this month. */
@Composable
private fun androidx.glance.layout.ColumnScope.Upcoming(state: SubscriptionsState, look: WidgetLook, max: Int, totals: Boolean) {
    val ctx = LocalContext.current
    val muted = ColorProvider(look.muted)
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(ctx.getString(R.string.wdg_subscriptions), style = TextStyle(color = muted, fontSize = 12.sp, fontWeight = FontWeight.Medium), modifier = GlanceModifier.defaultWeight())
        Text(ctx.getString(R.string.wdg_sub_per_month, state.monthly), style = TextStyle(color = muted, fontSize = 12.sp), maxLines = 1)
    }
    Spacer(GlanceModifier.height(8.dp))
    // A column of their own: a widget's column draws only its first ten children.
    Column(GlanceModifier.fillMaxWidth()) {
    state.rows.take(max).forEachIndexed { i, row ->
        Row(GlanceModifier.fillMaxWidth().padding(top = if (i > 0) 7.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
            Dot(row.color)
            Spacer(GlanceModifier.width(10.dp))
            Text(row.name, style = TextStyle(color = ColorProvider(look.text), fontSize = 14.sp, fontWeight = FontWeight.Medium), maxLines = 1, modifier = GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(8.dp))
            Text(row.whenText, style = TextStyle(color = ColorProvider(if (row.soon) look.bar else look.muted), fontSize = 12.sp), maxLines = 1)
            Spacer(GlanceModifier.width(10.dp))
            Text(row.amount, style = TextStyle(color = ColorProvider(look.text), fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
        }
    }
    }
    if (totals) {
        val more = state.count - max
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (more > 0) ctx.getString(R.string.wdg_sub_more, more) else "", style = TextStyle(color = muted, fontSize = 12.sp), modifier = GlanceModifier.defaultWeight())
            Text(state.leftThisMonth?.let { ctx.getString(R.string.wdg_sub_left_this_month, it) } ?: ctx.getString(R.string.wdg_sub_all_paid), style = TextStyle(color = muted, fontSize = 12.sp), maxLines = 1)
        }
    }
}

/** The category's colour, as a small round mark. */
@Composable
private fun Dot(color: Long) {
    Box(GlanceModifier.size(10.dp).cornerRadius(5.dp).background(Color(color))) {}
}

private val SMALL = DpSize(110.dp, 110.dp)
private val SMALL_TALL = DpSize(110.dp, 180.dp)
private val ROW = DpSize(250.dp, 56.dp)
private val MEDIUM = DpSize(250.dp, 110.dp)
private val LARGE = DpSize(250.dp, 220.dp)

class SubscriptionsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SubscriptionsWidget()
}
