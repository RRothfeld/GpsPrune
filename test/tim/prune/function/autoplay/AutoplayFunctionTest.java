package tim.prune.function.autoplay;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import tim.prune.data.DataPoint;
import tim.prune.data.Field;
import tim.prune.data.Latitude;
import tim.prune.data.Longitude;
import tim.prune.data.Track;

/**
 * Tests for AutoplayFunction and PointList timing per image/point
 */
public class AutoplayFunctionTest
{
	@Test
	public void testGeneratePointListUsingIndexesWholeSeconds()
	{
		PointList list = AutoplayFunction.generatePointListUsingIndexes(4, 3.0);

		list.set(0);
		assertEquals(0, list.getCurrentPointIndex());
		assertTrue(list.isAtStart());
		assertFalse(list.isFinished());
		assertEquals(3000L, list.getMillisUntilNextPoint(0));

		list.set(2999);
		assertEquals(0, list.getCurrentPointIndex());
		assertEquals(1L, list.getMillisUntilNextPoint(2999));

		list.set(3000);
		assertEquals(1, list.getCurrentPointIndex());
		assertEquals(3000L, list.getCurrentMilliseconds());
		assertEquals(3000L, list.getMillisUntilNextPoint(3000));

		list.set(6000);
		assertEquals(2, list.getCurrentPointIndex());
		assertEquals(6000L, list.getCurrentMilliseconds());

		list.set(9000);
		assertEquals(3, list.getCurrentPointIndex());
		assertTrue(list.isFinished());
		assertEquals(0L, list.getMillisUntilNextPoint(9000));
	}

	@Test
	public void testGeneratePointListUsingIndexesFractionalSeconds()
	{
		PointList list = AutoplayFunction.generatePointListUsingIndexes(3, 1.5);

		list.set(0);
		assertEquals(0, list.getCurrentPointIndex());
		assertEquals(1500L, list.getMillisUntilNextPoint(0));

		list.set(1500);
		assertEquals(1, list.getCurrentPointIndex());
		assertEquals(1500L, list.getCurrentMilliseconds());
		assertEquals(1500L, list.getMillisUntilNextPoint(1500));

		list.set(3000);
		assertEquals(2, list.getCurrentPointIndex());
		assertTrue(list.isFinished());
	}

	@Test
	public void testGeneratePointListUsingTimes()
	{
		Track track = new Track();
		// Timestamps spaced by 10s then 30s (ratio 1:3, 2 intervals total)
		DataPoint p0 = new DataPoint(Latitude.make("48.1"), Longitude.make("11.5"));
		p0.setFieldValue(Field.TIMESTAMP, "2026-06-01 10:00:00", false);
		DataPoint p1 = new DataPoint(Latitude.make("48.2"), Longitude.make("11.6"));
		p1.setFieldValue(Field.TIMESTAMP, "2026-06-01 10:00:10", false);
		DataPoint p2 = new DataPoint(Latitude.make("48.3"), Longitude.make("11.7"));
		p2.setFieldValue(Field.TIMESTAMP, "2026-06-01 10:00:40", false);
		track.appendPoint(p0);
		track.appendPoint(p1);
		track.appendPoint(p2);

		// Average 2.0 seconds per image across 2 intervals -> 4.0 seconds total:
		// interval 1 (10/40) = 1.0s (1000ms), interval 2 (30/40) = 3.0s (3000ms)
		PointList list = AutoplayFunction.generatePointListUsingTimes(track, 2.0);

		list.set(0);
		assertEquals(0, list.getCurrentPointIndex());
		assertEquals(1000L, list.getMillisUntilNextPoint(0));

		list.set(1000);
		assertEquals(1, list.getCurrentPointIndex());
		assertEquals(1000L, list.getCurrentMilliseconds());
		assertEquals(3000L, list.getMillisUntilNextPoint(1000));

		list.set(4000);
		assertEquals(2, list.getCurrentPointIndex());
		assertTrue(list.isFinished());
	}

	@Test
	public void testEmptyAndSinglePointList()
	{
		PointList empty = AutoplayFunction.generatePointListUsingIndexes(0, 2.0);
		assertTrue(empty.isEmpty());
		assertEquals(-1, empty.getCurrentPointIndex());
		assertTrue(empty.isFinished());
		assertEquals(0L, empty.getCurrentMilliseconds());
		assertEquals(0L, empty.getMillisUntilNextPoint(0));

		PointList single = AutoplayFunction.generatePointListUsingIndexes(1, 2.0);
		assertFalse(single.isEmpty());
		assertEquals(0, single.getCurrentPointIndex());
		assertTrue(single.isAtStart());
		assertTrue(single.isFinished());
		assertEquals(0L, single.getMillisUntilNextPoint(0));
	}

	@Test
	public void testPointListReadyImmediatelyAfterGenerationAndSafeAfterSetPoint()
	{
		PointList generated = AutoplayFunction.generatePointListUsingIndexes(5, 2.0);
		assertFalse(generated.isEmpty());
		assertTrue(generated.isAtStart());
		assertFalse(generated.isFinished());
		assertEquals(0, generated.getCurrentPointIndex());

		// Also verify raw PointList never throws ArrayIndexOutOfBoundsException after setPoint()
		PointList raw = new PointList(2);
		raw.setPoint(0, 10);
		raw.setPoint(2000, 20);
		assertFalse(raw.isEmpty());
		assertEquals(-1, raw.getCurrentPointIndex());
		raw.set(0);
		assertEquals(10, raw.getCurrentPointIndex());
	}
}
