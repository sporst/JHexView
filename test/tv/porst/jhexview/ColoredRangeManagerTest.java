package tv.porst.jhexview;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.awt.Color;
import java.util.Arrays;
import java.util.Random;

import org.junit.jupiter.api.Test;

class ColoredRangeManagerTest {

	private final ColoredRangeManager manager = new ColoredRangeManager();

	private void add(final long start, final long size) {
		manager.addRange(new ColoredRange(start, size, Color.RED, Color.BLUE));
	}

	/** Shows the coloring of the first 30 offsets, '#' being colored. */
	private String coverage() {
		final StringBuilder sb = new StringBuilder();
		for (int i = 0; i < 30; i++) {
			sb.append(manager.findRangeWith(i) != null ? '#' : '.');
		}
		return sb.toString();
	}

	private static String expected(final int from, final int to) {
		final StringBuilder sb = new StringBuilder();
		for (int i = 0; i < 30; i++) {
			sb.append(i >= from && i < to ? '#' : '.');
		}
		return sb.toString();
	}

	@Test
	void removingBeforeARangeLeavesItAlone() {
		for (final int size : new int[] { 3, 5, 9 }) {
			manager.clear();
			add(20, 5);
			manager.removeRange(0, size);
			assertEquals(expected(20, 25), coverage(), "size " + size);
		}
	}

	@Test
	void removingAcrossTheStartKeepsTheEnd() {
		add(10, 10);
		manager.removeRange(5, 10);
		assertEquals(expected(15, 20), coverage());
	}

	@Test
	void removingAcrossTheEndKeepsTheStart() {
		add(10, 10);
		manager.removeRange(15, 10);
		assertEquals(expected(10, 15), coverage());
	}

	@Test
	void removingTheMiddleSplitsTheRange() {
		add(10, 10);
		manager.removeRange(13, 4);
		assertEquals("..........###....###..........", coverage());
	}

	@Test
	void removingCoversSeveralRanges() {
		add(2, 4);
		add(8, 4);
		add(14, 4);
		manager.removeRange(4, 12);
		assertEquals("..##............##............", coverage());
	}

	@Test
	void supportsRangesLargerThanAnInt() {
		add(10, 5000000000L);
		assertEquals(expected(10, 30), coverage());
		assertNotNull(manager.findRangeWith(5000000009L));
		assertNull(manager.findRangeWith(5000000010L));

		manager.removeRange(15, 4000000000L);
		assertEquals(expected(10, 15), coverage());
		assertNull(manager.findRangeWith(4000000014L));
		assertNotNull(manager.findRangeWith(4000000015L));
		assertNotNull(manager.findRangeWith(5000000009L));
	}

	@Test
	void rangesCanReachBehindTheLargestOffset() {
		add(10, Long.MAX_VALUE);
		assertEquals(expected(10, 30), coverage());
		manager.removeRange(20, Long.MAX_VALUE);
		assertEquals(expected(10, 20), coverage());
	}

	/** Compares random changes with an array that holds the color of every byte. */
	@Test
	void newRangesReplaceOlderRanges() {
		final Random random = new Random(1);
		for (int run = 0; run < 200; run++) {
			manager.clear();
			final Color[] colors = new Color[40];
			for (int i = 0; i < 20; i++) {
				final int start = random.nextInt(colors.length);
				final int size = 1 + random.nextInt(colors.length - start);
				if (random.nextInt(4) == 0) {
					manager.removeRange(start, size);
					Arrays.fill(colors, start, start + size, null);
				}
				else {
					final Color color = new Color(i + 1);
					manager.addRange(new ColoredRange(start, size, color, null));
					Arrays.fill(colors, start, start + size, color);
				}
				for (int offset = 0; offset < colors.length; offset++) {
					final ColoredRange range = manager.findRangeWith(offset);
					assertEquals(colors[offset], range == null ? null : range.getColor());
				}
			}
		}
	}
}
