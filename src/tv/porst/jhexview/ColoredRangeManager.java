package tv.porst.jhexview;

import java.util.ArrayList;
import java.util.Collections;

public final class ColoredRangeManager {

	private final ArrayList<ColoredRange> ranges = new ArrayList<ColoredRange>();

	public void addRange(final ColoredRange range) {
		ranges.add(range);
		Collections.sort(ranges);
	}

	public void clear() {
		ranges.clear();
	}

	public ColoredRange findRange(final long offset) {

		for (final ColoredRange range : ranges) {
			if (range.getStart() >= offset) {
				return range;
			}
		}

		return null;
	}

	public ColoredRange findRangeWith(final long offset) {

		for (final ColoredRange range : ranges) {
			if (range.containsOffset(offset)) {
				return range;
			}
		}

		return null;
	}

	public void removeRange(final long offset, final int size) {

		final long end = offset + size;

		for (final ColoredRange range : new ArrayList<ColoredRange>(ranges)) {

			final long rangeStart = range.getStart();
			final long rangeEnd = rangeStart + range.getSize();

			if (rangeEnd <= offset || rangeStart >= end) {
				continue;
			}

			ranges.remove(range);

			// Keep the parts before and after the removed area.
			if (rangeStart < offset) {
				addRange(new ColoredRange(rangeStart, (int) (offset - rangeStart),
						range.getColor(), range.getBackgroundColor()));
			}

			if (rangeEnd > end) {
				addRange(new ColoredRange(end, (int) (rangeEnd - end),
						range.getColor(), range.getBackgroundColor()));
			}
		}
	}
}
