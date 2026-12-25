package tv.porst.jhexview;

import java.awt.Color;

public class ColoredRange implements Comparable<ColoredRange> {

	private final Color fcolor;

	private final long start;

	private final long size;

	private final Color bgcolor;

	public ColoredRange(final long start, final long size, final Color fcolor,
			final Color bgcolor) {

		this.start = start;
		this.size = size;
		this.fcolor = fcolor;
		this.bgcolor = bgcolor;
	}

	@Override
	public int compareTo(final ColoredRange arg0) {
		return Long.compare(start, arg0.start);
	}

	public boolean containsOffset(final long offset) {
		return offset >= start && offset - start < size;
	}

	public Color getBackgroundColor() {
		return bgcolor;
	}

	public Color getColor() {
		return fcolor;
	}

	public long getSize() {
		return size;
	}

	public long getStart() {
		return start;
	}
}