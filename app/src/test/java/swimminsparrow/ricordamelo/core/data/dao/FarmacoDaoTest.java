package swimminsparrow.ricordamelo.core.data.dao;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import swimminsparrow.ricordamelo.core.data.models.Farmaco;
import swimminsparrow.ricordamelo.core.data.models.ReminderTime;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
public class FarmacoDaoTest {

    private Context context;
    private FarmacoDao dao;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        dao = FarmacoDao.getInstance(context);
        // Clear existing data from previous tests
        List<Farmaco> existing = dao.getAll();
        for (Farmaco f : existing) {
            dao.delete(f.getId());
        }
    }

    @Test
    public void testInsertAndGetById() {
        List<ReminderTime> times = new ArrayList<>(Arrays.asList(
                new ReminderTime(8, 30),
                new ReminderTime(20, 0)
        ));
        List<Integer> days = new ArrayList<>(Arrays.asList(1, 1, 1, 1, 1, 0, 0));

        Farmaco farmaco = new Farmaco.Builder()
                .nome("Ibuprofene")
                .times(times)
                .imagePath("/img/path.jpg")
                .days(days)
                .whenToFinish(0)
                .forever(1)
                .build();
        long newId = dao.insert(farmaco);
        assertTrue(newId > 0);

        Farmaco retrieved = dao.getById((int) newId);
        assertNotNull(retrieved);
        assertEquals("Ibuprofene", retrieved.getNome());
        assertEquals("/img/path.jpg", retrieved.getImagePath());
        assertEquals(2, retrieved.getTimesCount());
        assertEquals("08:30", retrieved.getTime(0).getFormatted());
        assertEquals("20:00", retrieved.getTime(1).getFormatted());
        assertTrue(retrieved.isForever());
    }

    @Test
    public void testGetAllAndCount() {
        assertEquals(0, dao.getAll().size());

        List<Integer> days = new ArrayList<>(Arrays.asList(1, 1, 1, 1, 1, 1, 1));

        Farmaco f1 = new Farmaco.Builder()
                .nome("Farmaco A")
                .addTime(10, 0)
                .days(days)
                .build();
        Farmaco f2 = new Farmaco.Builder()
                .nome("Farmaco B")
                .addTime(10, 0)
                .days(days)
                .build();

        dao.insert(f1);
        dao.insert(f2);

        assertEquals(2, dao.getAll().size());
        List<Farmaco> list = dao.getAll();
        assertEquals(2, list.size());
        assertTrue(dao.existsByName("Farmaco A"));
        assertFalse(dao.existsByName("Farmaco Z"));
    }

    @Test
    public void testDelete() {
        Farmaco f = new Farmaco.Builder()
                .nome("Da Cancellare")
                .addTime(12, 0)
                .build();
        long id = dao.insert(f);

        assertEquals(1, dao.getAll().size());
        dao.delete((int) id);
        assertEquals(0, dao.getAll().size());
        assertNull(dao.getById((int) id));
    }
}
