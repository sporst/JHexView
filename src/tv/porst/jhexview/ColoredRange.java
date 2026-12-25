package tv.porst.jhexview;

import java.awt.Color;

/**
 * Range of bytes that is shown in special colors.
 */
public class ColoredRange implements Comparable<ColoredRange> {

	private final Color fcolor;

	private final long start;

	private final long size;

	private final Color bgcolor;

	/**
	 * Creates a new range.
	 *
	 * @param start The offset of the first byte.
	 * @param size The number of bytes.
	 * @param fcolor The text color or null to keep the default.
	 * @param bgcolor The background color or null to keep the default.
	 */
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

	/**
	 * Determines whether an offset is inside the range.
	 *
	 * @param offset The offset.
	 *
	 * @return True, if the offset is inside the range. False, otherwise.
	 */
	public boolean containsOffset(final long offset) {
		return offset >= start && offset - start < size;
	}

	/**
	 * Returns the background color.
	 *
	 * @return The background color or null to keep the default.
	 */
	public Color getBackgroundColor() {
		return bgcolor;
	}

	/**
	 * Returns the text color.
	 *
	 * @return The text color or null to keep the default.
	 */
	public Color getColor() {
		return fcolor;
	}

	/**
	 * Returns the number of bytes.
	 *
	 * @return The number of bytes.
	 */
	public long getSize() {
		return size;
	}

	/**
	 * Returns the offset of the first byte.
	 *
	 * @return The offset of the first byte.
	 */
	public long getStart() {
		return start;
	}
}