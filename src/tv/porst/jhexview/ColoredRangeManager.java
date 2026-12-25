package tv.porst.jhexview;

import java.util.ArrayList;
import java.util.Collections;

/**
 * Colored ranges of one level.
 */
public final class ColoredRangeManager {

	private final ArrayList<ColoredRange> ranges = new ArrayList<ColoredRange>();

	/**
	 * Adds a range.
	 *
	 * @param range The range to add.
	 */
	public void addRange(final ColoredRange range) {
		ranges.add(range);
		Collections.sort(ranges);
	}

	/**
	 * Removes all ranges.
	 */
	public void clear() {
		ranges.clear();
	}

	/**
	 * Finds the first range that starts at or after an offset.
	 *
	 * @param offset The offset.
	 *
	 * @return The range or null if there is none.
	 */
	public ColoredRange findRange(final long offset) {

		for (final ColoredRange range : ranges) {
			if (range.getStart() >= offset) {
				return range;
			}
		}

		return null;
	}

	/**
	 * Finds the first range that contains an offset.
	 *
	 * @param offset The offset.
	 *
	 * @return The range or null if there is none.
	 */
	public ColoredRange findRangeWith(final long offset) {

		for (final ColoredRange range : ranges) {
			if (range.containsOffset(offset)) {
				return range;
			}
		}

		return null;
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
	public void removeRange(final long offset, final long size) {

		final long end = getEnd(offset, size);

		for (final ColoredRange range : new ArrayList<ColoredRange>(ranges)) {

			final long rangeStart = range.getStart();
			final long rangeEnd = getEnd(rangeStart, range.getSize());

			if (rangeEnd <= offset || rangeStart >= end) {
				continue;
			}

			ranges.remove(range);

			// Keep the parts before and after the removed area.
			if (rangeStart < offset) {
				addRange(new ColoredRange(rangeStart, offset - rangeStart,
						range.getColor(), range.getBackgroundColor()));
			}

			if (rangeEnd > end) {
				addRange(new ColoredRange(end, rangeEnd - end,
						range.getColor(), range.getBackgroundColor()));
			}
		}
	}
}
