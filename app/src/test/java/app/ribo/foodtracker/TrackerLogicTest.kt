package app.ribo.foodtracker

import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class TrackerLogicTest {
    private val root=NodeEntity(1,"Energy Drinks")
    private val brand=NodeEntity(2,"Red Bull",1)
    private val flavor=NodeEntity(3,"Peach",2,true)
    private val events=listOf(EventEntity(10,3,100,"photo.jpg"),EventEntity(11,3,200),EventEntity(12,2,300))

    @Test fun namesAreTrimmedAndLimited() { assertEquals("Peach",cleanNodeName("  Peach  "));assertEquals(120,cleanNodeName("x".repeat(150)).length) }
    @Test fun nestedTreeCountsRollUp() { assertEquals(3,descendantCount(root,listOf(root,brand,flavor),directCounts(events))) }
    @Test fun countsStayConsistentWithEvents() { assertEquals(1,directCounts(events)[2]);assertEquals(2,directCounts(events)[3]);assertEquals(3,directCounts(events).values.sum()) }
    @Test fun productGalleryIncludesDirectAndFlavorPhotosOnce() { val direct=EventEntity(20,2,400,"brand.jpg");val duplicate=EventEntity(21,3,500,"photo.jpg");assertEquals(listOf("brand.jpg","photo.jpg"),galleryEvents(brand,listOf(root,brand,flavor),listOf(direct,duplicate)+events).map{it.photoPath}.distinct()) }
    @Test fun decrementTargetsLatestWithoutGoingNegative() { assertEquals(11L,latestNodeEvent(events,3)?.id);assertNull(latestNodeEvent(events,99)) }
    @Test fun weekUsesMondayBoundary() { val now=time(2026,Calendar.JANUARY,1,14);val r=rangeFor(Period.WEEK,0,now,Locale.US);assertEquals(time(2025,Calendar.DECEMBER,29,0),r.start);assertEquals(time(2026,Calendar.JANUARY,5,0),r.end) }
    @Test fun monthUsesCalendarMonthBoundary() { val r=rangeFor(Period.MONTH,-1,time(2026,Calendar.MARCH,15,12),Locale.US);assertEquals(time(2026,Calendar.FEBRUARY,1,0),r.start);assertEquals(time(2026,Calendar.MARCH,1,0),r.end) }
    @Test fun yearHandlesLeapYearBoundary() { val r=rangeFor(Period.YEAR,0,time(2024,Calendar.JUNE,5,12),Locale.US);assertEquals(time(2024,Calendar.JANUARY,1,0),r.start);assertEquals(time(2025,Calendar.JANUARY,1,0),r.end) }
    @Test fun newInstallDefaultsToMidnightDark() { val prefs=AppearancePrefs();assertEquals("Midnight",prefs.preset);assertTrue(prefs.dark);assertEquals(7,prefs.gradientTargets) }
    @Test fun everyPresetProvidesLightAndDarkVariants() { presets.keys.forEach{name->assertTrue(presetFor(name,true).dark);assertFalse(presetFor(name,false).dark)} }
    private fun time(y:Int,m:Int,d:Int,h:Int)=Calendar.getInstance(Locale.US).apply{timeZone=TimeZone.getDefault();clear();set(y,m,d,h,0,0)}.timeInMillis
}
