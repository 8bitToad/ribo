package app.ribo.foodtracker

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseTest {
    private lateinit var db: TrackerDatabase
    private lateinit var dao: TrackerDao
    private val context = ApplicationProvider.getApplicationContext<Context>()
    @Before fun setup() { db=Room.inMemoryDatabaseBuilder(context,TrackerDatabase::class.java).allowMainThreadQueries().build();dao=db.dao() }
    @After fun close() { db.close() }

    @Test fun createsNestedCategoriesAndRenames()=runBlocking {
        val root=dao.add(NodeEntity(name="Energy"));val brand=dao.add(NodeEntity(name="Red Bull",parentId=root));val product=dao.add(NodeEntity(name="Peach",parentId=brand,isProduct=true))
        assertEquals(3,dao.nodes().first().size);dao.rename(product,"Peach edition");assertEquals("Peach edition",dao.node(product)?.name)
    }
    @Test fun deletingParentCascadesEvents()=runBlocking {
        val root=dao.add(NodeEntity(name="Noodles"));val item=dao.add(NodeEntity(name="Spicy",parentId=root,isProduct=true));dao.addEvent(EventEntity(nodeId=item,timestamp=1,photoPath="combined.jpg",rearPhotoPath="rear.jpg",frontPhotoPath="front.jpg"))
        dao.delete(dao.node(root)!!);assertTrue(dao.nodes().first().isEmpty());assertTrue(dao.events().first().isEmpty())
    }
    @Test fun editingAndDeletingEventsPreservesCorrectCounts()=runBlocking {
        val item=dao.add(NodeEntity(name="Original",isProduct=true));val id=dao.addEvent(EventEntity(nodeId=item,timestamp=1));dao.editEvent(id,item,500,"corrected");val edited=dao.events().first().single();assertEquals(500,edited.timestamp);assertEquals("corrected",edited.note);dao.deleteEvent(edited);assertTrue(dao.events().first().isEmpty())
    }
    @Test fun photoReferencesPersist()=runBlocking {
        val product=dao.add(NodeEntity(name="Photo product"));val item=dao.add(NodeEntity(name="Photo item",parentId=product,isProduct=true));dao.addEvent(EventEntity(nodeId=item,timestamp=1,photoPath="combined.jpg",rearPhotoPath="rear.jpg",frontPhotoPath="front.jpg"));val event=dao.events().first().single();dao.editEvent(event.id,product,event.timestamp,event.note)
        val saved=dao.events().first().single();assertEquals("combined.jpg",saved.photoPath);assertEquals("rear.jpg",saved.rearPhotoPath);assertEquals("front.jpg",saved.frontPhotoPath)
    }
}
