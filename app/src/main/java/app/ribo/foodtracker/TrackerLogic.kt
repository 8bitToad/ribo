package app.ribo.foodtracker

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal enum class Period(val label: String) { WEEK("Week"), MONTH("Month"), YEAR("Year") }
internal data class StatRange(val start: Long, val end: Long, val label: String)
internal fun cleanNodeName(value: String) = value.trim().take(120)
internal fun latestNodeEvent(events: List<EventEntity>, nodeId: Long) = events.asSequence().filter { it.nodeId == nodeId }.maxByOrNull { it.timestamp }
internal fun descendantCount(node: NodeEntity, nodes: List<NodeEntity>, counts: Map<Long, Int>): Int = (counts[node.id] ?: 0) + nodes.filter { it.parentId == node.id }.sumOf { descendantCount(it, nodes, counts) }
internal fun directCounts(events: List<EventEntity>) = events.groupingBy { it.nodeId }.eachCount()
internal fun descendantIds(node: NodeEntity, nodes: List<NodeEntity>): Set<Long> = setOf(node.id) + nodes.filter { it.parentId == node.id }.flatMap { descendantIds(it, nodes) }
internal fun galleryEvents(node: NodeEntity, nodes: List<NodeEntity>, events: List<EventEntity>) = descendantIds(node,nodes).let { ids -> events.filter { it.nodeId in ids && it.photoPath != null }.distinctBy { it.photoPath } }
internal fun rangeFor(period: Period, offset: Int, now: Long = System.currentTimeMillis(), locale: Locale = Locale.getDefault()): StatRange {
    val cal = Calendar.getInstance(locale).apply {
        firstDayOfWeek = Calendar.MONDAY
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        when(period) {
            Period.WEEK -> { set(Calendar.DAY_OF_WEEK, Calendar.MONDAY); add(Calendar.WEEK_OF_YEAR, offset) }
            Period.MONTH -> { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, offset) }
            Period.YEAR -> { set(Calendar.DAY_OF_YEAR, 1); add(Calendar.YEAR, offset) }
        }
    }
    val start = cal.timeInMillis
    cal.add(when(period) { Period.WEEK -> Calendar.WEEK_OF_YEAR; Period.MONTH -> Calendar.MONTH; Period.YEAR -> Calendar.YEAR }, 1)
    return StatRange(start, cal.timeInMillis, SimpleDateFormat(if(period == Period.YEAR) "yyyy" else if(period == Period.WEEK) "MMM d, yyyy" else "MMM yyyy", locale).format(start))
}
