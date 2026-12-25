package tv.porst.jhexview;

import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;
import java.util.TreeMap;

/**
 * Colored ranges of one level. They never overlap because new ranges replace
 * the older ones below them.
 */
final class ColoredRangeManager {

	/**
	 * The ranges by the offset of their first byte.
	 */
	private final TreeMap<Long, ColoredRange> m_ranges = new TreeMap<Long, ColoredRange>();

	/**
	 * Adds a range. It replaces the colors that its bytes had before.
	 *
	 * @param range The range to add.
	 */
	void addRange(final ColoredRange range) {
		removeRange(range.getStart(), range.getSize());

		m_ranges.put(range.getStart(), range);
	}

	/**
	 * Removes all ranges.
	 */
	void clear() {
		m_ranges.clear();
	}

	/**
	 * Finds the range that contains an offset.
	 *
	 * @param offset The offset.
	 *
	 * @return The range or null if there is none.
	 */
	ColoredRange findRangeWith(final long offset) {

		final Entry<Long, ColoredRange> entry = m_ranges.floorEntry(offset);

		return entry != null && entry.getValue().containsOffset(offset) ? entry.getValue() : null;
	}

	/**
	 * Returns the offset after a range, or the largest offset if the range ends behind it.
	 */
	private static long getEnd(final long offset, final long size) {
		return size > Long.MAX_VALUE - offset ? Long.MAX_VALUE : offset + size;
	}

	/**
	 * Removes the colors of an area. Ranges that are partly inside the area are cut.
	 *
	 * @param offset The offset of the first byte of the area.
	 * @param size The number of bytes in the area.
	 */
	void removeRange(final long offset, final long size) {

		final long end = getEnd(offset, size);

		final List<ColoredRange> affected = new ArrayList<ColoredRange>(m_ranges.subMap(offset, end).values());

		final Entry<Long, ColoredRange> before = m_ranges.lowerEntry(offset);

		if (before != null && before.getValue().containsOffset(offset)) {
			affected.add(before.getValue());
		}

		for (final ColoredRange range : affected) {

			final long rangeStart = range.getStart();
			final long rangeEnd = getEnd(rangeStart, range.getSize());

			m_ranges.remove(rangeStart);

			// Keep the parts before and after the removed area.
			if (rangeStart < offset) {
				m_ranges.put(rangeStart, new ColoredRange(rangeStart, offset - rangeStart,
						range.getColor(), range.getBackgroundColor()));
			}

			if (rangeEnd > end) {
				m_ranges.put(end, new ColoredRange(end, rangeEnd - end,
						range.getColor(), range.getBackgroundColor()));
			}
		}
	}
}
