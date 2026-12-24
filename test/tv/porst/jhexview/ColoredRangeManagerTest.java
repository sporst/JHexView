package tv.porst.jhexview;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;

import org.junit.jupiter.api.Test;

class ColoredRangeManagerTest {

	private final ColoredRangeManager manager = new ColoredRangeManager();

	private void add(final long start, final int size) {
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
	void comparesOffsetsMoreThanAnIntApart() {
		final ColoredRange low = new ColoredRange(0, 1, null, null);
		final ColoredRange high = new ColoredRange(0x80000000L, 1, null, null);
		assertTrue(low.compareTo(high) < 0);
		assertTrue(high.compareTo(low) > 0);
	}
}
