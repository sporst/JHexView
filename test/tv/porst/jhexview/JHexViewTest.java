package tv.porst.jhexview;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.RepaintManager;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import tv.porst.jhexview.JHexView.DefinitionStatus;

class JHexViewTest {

	/** Data that is generated or stored. */
	private static class Provider implements IDataProvider {
		final byte[] bytes;
		final long length;

		Provider(final byte[] bytes) {
			this.bytes = bytes;
			this.length = bytes.length;
		}

		/** Zero-filled data that is not held in memory. */
		Provider(final long length) {
			this.bytes = null;
			this.length = length;
		}

		private void check(final long offset, final int size) {
			if (offset < 0 || offset + size > length) {
				throw new IndexOutOfBoundsException(offset + "+" + size);
			}
		}

		public void addListener(final IDataChangedListener listener) { }

		public void removeListener(final IDataChangedListener listener) { }

		public byte[] getData(final long offset, final int size) {
			check(offset, size);
			if (bytes == null) {
				return new byte[size];
			}
			final int start = (int) offset;
			return Arrays.copyOfRange(bytes, start, start + size);
		}

		public long getDataLength() {
			return length;
		}

		public boolean hasData(final long start, final int size) {
			return true;
		}

		public boolean isEditable() {
			return true;
		}

		public boolean keepTrying() {
			return false;
		}

		public void setData(final long offset, final byte[] data) {
			check(offset, data.length);
			System.arraycopy(data, 0, bytes, (int) offset, data.length);
		}
	}

	private JHexView view;

	private interface Block {
		void run() throws Exception;
	}

	private static void onEdt(final Block block) throws Exception {
		final Throwable[] error = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				block.run();
			} catch (final Throwable t) {
				error[0] = t;
			}
		});
		if (error[0] != null) {
			throw new AssertionError(error[0]);
		}
	}

	private void open(final IDataProvider provider, final long base, final int height) throws Exception {
		onEdt(() -> {
			view = new JHexView();
			view.setBaseAddress(base);
			view.setSize(800, height);
			view.doLayout();
			if (provider != null) {
				view.setData(provider);
			}
		});
		onEdt(() -> { }); // Let the resize event arrive.
		paint();
	}

	private BufferedImage paint() throws Exception {
		final BufferedImage image = new BufferedImage(800, view.getHeight(), BufferedImage.TYPE_INT_RGB);
		onEdt(() -> view.paint(image.getGraphics()));
		return image;
	}

	private void type(final char c) throws Exception {
		onEdt(() -> view.getKeyListeners()[0].keyPressed(
				new KeyEvent(view, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.getExtendedKeyCodeForChar(c), c)));
	}

	private void press(final String action) throws Exception {
		onEdt(() -> view.getActionMap().get(action).actionPerformed(new ActionEvent(view, 0, action)));
	}

	private static int count(final BufferedImage image, final Color color) {
		int count = 0;
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				if ((image.getRGB(x, y) & 0xFFFFFF) == (color.getRGB() & 0xFFFFFF)) {
					count++;
				}
			}
		}
		return count;
	}

	private static int[] pixels(final BufferedImage image, final int x, final int width) {
		return image.getRGB(x, 0, width, image.getHeight() - 20, null, 0, width);
	}

	@AfterEach
	void tearDown() throws Exception {
		if (view != null) {
			onEdt(view::dispose);
		}
	}

	@Test
	void selectionOffsetsIncludeTheBaseAddress() throws Exception {
		open(new Provider(new byte[64]), 0x1000, 300);
		onEdt(() -> {
			view.setSelection(0x1002, 2);
		});
		assertEquals(0x1002, view.getFirstSelectedOffset());
		assertEquals(2, view.getSelectedByteCount());
	}

	@Test
	void typingHexDigitsWorksWithAnOddBaseAddress() throws Exception {
		final Provider provider = new Provider(new byte[4]);
		open(provider, 1, 300);
		type('A');
		type('5');
		assertArrayEquals(new byte[] { (byte) 0xA5, 0, 0, 0 }, provider.bytes);
	}

	@Test
	void typingAtTheEndIsIgnored() throws Exception {
		final Provider provider = new Provider(new byte[2]);
		open(provider, 0, 300);
		onEdt(() -> view.setCurrentOffset(2));
		type('A');
		assertArrayEquals(new byte[2], provider.bytes);
	}

	@Test
	void flippedViewDrawsAScrolledIncompleteColumn() throws Exception {
		open(new Provider(new byte[16 * 40 + 1]), 0, 150);
		onEdt(() -> {
			view.setFlipBytes(true);
			view.setCurrentOffset(16 * 40);
		});
		assertEquals(view.getLastOffset(), view.getFirstVisibleOffset() + view.getVisibleBytes());
		paint();
	}

	@Test
	void theLastRowCanBeReached() throws Exception {
		open(new Provider(new byte[16 * 40 + 1]), 0, 150);
		onEdt(() -> view.setCurrentOffset(16 * 40));
		assertEquals(view.getLastOffset(), view.getFirstVisibleOffset() + view.getVisibleBytes());
	}

	@Test
	void flippedIncompleteColumnIsReversed() throws Exception {
		// Flipping 1,2,3 has to look like an unflipped 3,2,1.
		open(new Provider(new byte[] { 1, 2, 3 }), 0, 100);
		onEdt(() -> {
			view.setBytesPerColumn(4);
			view.setFlipBytes(true);
		});
		final int width = view.getHexViewWidth();
		final int[] flipped = pixels(paint(), 80, width);
		onEdt(view::dispose);
		open(new Provider(new byte[] { 3, 2, 1 }), 0, 100);
		onEdt(() -> view.setBytesPerColumn(4));
		assertArrayEquals(pixels(paint(), 80, width), flipped);
	}

	@Test
	void editingAFlippedIncompleteColumnStaysInBounds() throws Exception {
		final Provider provider = new Provider(new byte[3]);
		open(provider, 0, 300);
		onEdt(() -> {
			view.setBytesPerColumn(4);
			view.setFlipBytes(true);
		});
		type('7');
		assertArrayEquals(new byte[] { 0, 0, 0x70 }, provider.bytes);
	}

	@Test
	void arrowKeysAreIgnoredWithoutData() throws Exception {
		open(null, 0, 300);
		press("RIGHT");
		press("PAGE_DOWN");
		assertEquals(0, view.getCurrentOffset());
	}

	@Test
	void highBytesAreNotDrawnAsHalfwidthKatakana() throws Exception {
		// 0x80 is a control character and has to be drawn as a dot.
		final byte[] high = new byte[16];
		Arrays.fill(high, (byte) 0x80);
		open(new Provider(high), 0, 100);
		final int x = 100 + view.getHexViewWidth() + 5;
		final int[] actual = pixels(paint(), x, 200);
		onEdt(view::dispose);
		final byte[] dots = new byte[16];
		Arrays.fill(dots, (byte) '.');
		open(new Provider(dots), 0, 100);
		assertArrayEquals(pixels(paint(), x, 200), actual);
	}

	@Test
	void scrollsInDataLargerThanOneGigabyte() throws Exception {
		open(new Provider(1500000000), 0, 300);
		onEdt(() -> view.setCurrentOffset(1400000000));
		paint();
		final long first = view.getFirstVisibleOffset();
		assertTrue(first <= 1400000000 && first + view.getVisibleBytes() > 1400000000, "first visible: " + first);
		press("RIGHT");
		press("RIGHT");
		assertEquals(1400000001, view.getCurrentOffset());
	}

	private JScrollBar verticalScrollBar() {
		return (JScrollBar) view.getComponent(0);
	}

	private void wheel(final int notches) throws Exception {
		onEdt(() -> view.getMouseWheelListeners()[0].mouseWheelMoved(new MouseWheelEvent(view, 0, 0, 0, 0, 0, 0, false,
				MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, notches)));
	}

	@Test
	void everyByteOfHugeDataCanBeReached() throws Exception {
		// 5 GB, and one petabyte, which has more rows than a scroll bar can handle.
		for (final long length : new long[] { 5000000003L, (1L << 50) + 3 }) {
			open(new Provider(length), 0, 300);
			for (final long offset : new long[] { length / 2 + 5, length - 1, 3000000000L, 7 }) {
				onEdt(() -> view.gotoOffset(offset));
				paint();
				final long first = view.getFirstVisibleOffset();
				assertTrue(first <= offset && offset < first + view.getVisibleBytes(), offset + " is not in " + first);
				assertEquals(offset, view.getCurrentOffset());
			}

			// The wheel scrolls single rows.
			onEdt(() -> view.gotoOffset(length / 2));
			final long first = view.getFirstVisibleOffset();
			wheel(1);
			assertEquals(first + 16, view.getFirstVisibleOffset());
			wheel(-3);
			assertEquals(first - 32, view.getFirstVisibleOffset());

			// Resizing keeps the exact row.
			onEdt(() -> {
				view.setSize(800, 320);
				view.doLayout();
			});
			onEdt(() -> { });
			assertEquals(first - 32, view.getFirstVisibleOffset());

			// Clicks hit the right byte. asciiX() expects offsets with 8 digits.
			onEdt(() -> view.setAddressMode(JHexView.AddressMode.BIT32));
			paint();
			mouse(MouseEvent.MOUSE_PRESSED, asciiX(3), 12);
			assertEquals(first - 32 + 3, view.getCurrentOffset());

			onEdt(() -> verticalScrollBar().setValue(verticalScrollBar().getMaximum()));
			paint();
			assertEquals(length, view.getFirstVisibleOffset() + view.getVisibleBytes());
			onEdt(() -> verticalScrollBar().setValue(0));
			assertEquals(0, view.getFirstVisibleOffset());
			tearDown();
		}
	}

	@Test
	void aDataProviderOnlyNeedsTwoMethods() throws Exception {
		final IDataProvider provider = new IDataProvider() {
			@Override
			public byte[] getData(final long offset, final int length) {
				final byte[] data = new byte[length];
				Arrays.fill(data, (byte) 'x');
				return data;
			}

			@Override
			public long getDataLength() {
				return 64;
			}
		};
		open(provider, 0, 100);
		assertEquals(DefinitionStatus.DEFINED, view.getDefinitionStatus());
		type('1'); // The data can't be edited.
		assertEquals(0, view.getCurrentOffset());
		assertThrows(UnsupportedOperationException.class, () -> provider.setData(0, new byte[1]));
	}

	@Test
	void changingTheRowLayoutUpdatesTheHexViewWidth() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		final int before = view.getHexViewWidth();
		onEdt(() -> view.setBytesPerRow(32));
		final int wide = view.getHexViewWidth();
		assertTrue(wide > before);
		onEdt(() -> view.setColumnSpacing(10));
		assertTrue(view.getHexViewWidth() > wide);
	}

	@Test
	void nullRangeColorsKeepTheDefaults() throws Exception {
		open(new Provider(new byte[16]), 0, 100);
		final int[] plain = pixels(paint(), 0, 780);
		onEdt(() -> view.colorize(0, 0, 16, null, null));
		assertArrayEquals(plain, pixels(paint(), 0, 780));
	}

	@Test
	void nullColormapForegroundKeepsTheTextVisible() throws Exception {
		open(new Provider(new byte[16]), 0, 100);
		onEdt(() -> {
			view.setFontColorHexView1(Color.MAGENTA);
			view.setFontColorHexView2(Color.MAGENTA);
			view.setColormap((offset, value) -> ByteColors.background(Color.CYAN));
		});
		final BufferedImage image = paint();
		assertTrue(count(image, Color.CYAN) > 0);

		// Smooth text is blended with the background, so look for mostly magenta pixels.
		int magenta = 0;
		for (final int rgb : pixels(image, 0, 780)) {
			final Color color = new Color(rgb);
			if (color.getBlue() > 240 && color.getRed() > 128 && color.getGreen() < 128) {
				magenta++;
			}
		}
		assertTrue(magenta > 0);
	}

	@Test
	void textIsSmooth() throws Exception {
		open(new Provider(new byte[64]), 0, 100);
		final BufferedImage image = paint();

		// The edges of smooth characters are blended with the background.
		final Set<Integer> colors = new HashSet<Integer>();
		for (int y = 0; y < 70; y++) {
			for (int x = 0; x < 100 + view.getHexViewWidth(); x++) {
				colors.add(image.getRGB(x, y));
			}
		}
		assertTrue(colors.size() > 20, "Colors: " + colors.size());
	}

	@Test
	void textIsDrawnAtTheResolutionOfAScaledScreen() throws Exception {
		open(new Provider(new byte[64]), 0, 100);
		final int width = 100 + view.getHexViewWidth();
		final int height = 70;
		final BufferedImage image = new BufferedImage(2 * width, 2 * height, BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = image.createGraphics();
		g.scale(2, 2);
		onEdt(() -> view.paint(g));

		// An enlarged image consists of 2x2 blocks of the same color.
		int detailed = 0;
		for (int y = 0; y < 2 * height; y += 2) {
			for (int x = 0; x < 2 * width; x += 2) {
				final int rgb = image.getRGB(x, y);
				if (image.getRGB(x + 1, y) != rgb || image.getRGB(x, y + 1) != rgb || image.getRGB(x + 1, y + 1) != rgb) {
					detailed++;
				}
			}
		}
		assertTrue(detailed > 100, "detailed blocks: " + detailed);
	}

	@Test
	void typingHexDigitsReplacesTheStartOfTheSelection() throws Exception {
		for (final int[] selection : new int[][] { { 2, 5 }, { 7, -5 }, { 2, 6 } }) {
			final Provider provider = new Provider(new byte[4]);
			open(provider, 0, 300);
			onEdt(() -> {
				view.setCurrentOffset(selection[0] / 2);
				if (selection[0] % 2 == 1) {
					view.getActionMap().get("RIGHT").actionPerformed(new ActionEvent(view, 0, "RIGHT"));
				}
				view.setSelectionLength(selection[1]);
			});
			type('A');
			assertEquals(0, view.getSelectionLength());
			type('5');
			assertArrayEquals(new byte[] { 0, (byte) 0xA5, 0, 0 }, provider.bytes);
			onEdt(view::dispose);
		}
	}

	@Test
	void typingTextReplacesTheStartOfTheSelection() throws Exception {
		final Provider provider = new Provider(new byte[4]);
		open(provider, 0, 300);
		press("TAB");
		onEdt(() -> {
			view.setCurrentOffset(1);
			view.setSelectionLength(6);
		});
		type('x');
		type('y');
		assertArrayEquals(new byte[] { 0, 'x', 'y', 0 }, provider.bytes);
	}

	@Test
	void typingAnInvalidDigitKeepsTheSelection() throws Exception {
		final Provider provider = new Provider(new byte[4]);
		open(provider, 0, 300);
		onEdt(() -> view.setSelectionLength(4));
		type('g');
		assertEquals(4, view.getSelectionLength());
		assertArrayEquals(new byte[4], provider.bytes);
	}

	@Test
	void typingScrollsToTheStartOfTheSelection() throws Exception {
		open(new Provider(new byte[16 * 100]), 0, 150);
		onEdt(() -> {
			view.setSelectionLength(2 * 16 * 90);
			view.getMouseWheelListeners()[0].mouseWheelMoved(new MouseWheelEvent(view, 0, 0, 0, 0, 0, 0, false,
					MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, 80));
		});
		assertTrue(view.getFirstVisibleOffset() > 0);
		type('A');
		assertEquals(0, view.getFirstVisibleOffset());
	}

	@Test
	void simpleDataCanBeShownAndEditedAtABaseAddress() throws Exception {
		final byte[] bytes = new byte[64];
		open(new SimpleDataProvider(bytes), 0x1000, 300);
		onEdt(() -> view.setCurrentOffset(0x1001));
		type('A');
		assertEquals((byte) 0xA0, bytes[1]);
	}

	@Test
	void typingTextWithFlippedBytesChangesTheCharacterAtTheCaret() throws Exception {
		final Provider provider = new Provider(new byte[8]);
		open(provider, 0x1000, 300);
		onEdt(() -> {
			view.setBytesPerColumn(4);
			view.setFlipBytes(true);
		});
		press("TAB");
		onEdt(() -> view.setCurrentOffset(0x1000));
		type('a');
		type('b');
		type('c');
		assertArrayEquals(new byte[] { 'a', 'b', 'c', 0, 0, 0, 0, 0 }, provider.bytes);
	}

	private void mouse(final int id, final int x, final int y) throws Exception {
		final MouseEvent event = new MouseEvent(view, id, 0, 0, x, y, 1, false, MouseEvent.BUTTON1);
		onEdt(() -> {
			if (id == MouseEvent.MOUSE_PRESSED) {
				view.getMouseListeners()[0].mousePressed(event);
			}
			else {
				view.getMouseMotionListeners()[0].mouseDragged(event);
			}
		});
	}

	@Test
	void draggingAboveTheTopExtendsTheSelection() throws Exception {
		open(new Provider(new byte[16 * 100]), 0, 150);
		onEdt(() -> view.getMouseWheelListeners()[0].mouseWheelMoved(new MouseWheelEvent(view, 0, 0, 0, 0, 0, 0, false,
				MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, 2)));
		assertEquals(32, view.getFirstVisibleOffset());

		// Click into the first visible row, three nibbles from the left.
		mouse(MouseEvent.MOUSE_PRESSED, 111, 12);
		final long start = 2 * view.getCurrentOffset();
		assertTrue(start > 64 && start < 96, "start: " + start);

		mouse(MouseEvent.MOUSE_DRAGGED, 111, -5);
		assertEquals(-32, view.getSelectionLength());
		assertEquals(16, view.getFirstVisibleOffset());

		// The selection ends at the first byte.
		for (int i = 0; i < 5; i++) {
			mouse(MouseEvent.MOUSE_DRAGGED, 111, -5);
		}
		assertEquals(0, view.getFirstVisibleOffset());
		assertEquals(0, view.getFirstSelectedOffset());
		assertEquals(0, view.getCurrentOffset());
	}

	/** Draws eight bytes in columns of four with some of them selected. */
	private int[][] drawSelection(final byte[] bytes, final boolean flip, final boolean ascii, final int first, final int count) throws Exception {
		open(new Provider(bytes), 0x1002, 100);
		onEdt(() -> {
			view.setBytesPerColumn(4);
			view.setFlipBytes(flip);
			if (ascii) {
				view.getActionMap().get("TAB").actionPerformed(new ActionEvent(view, 0, "TAB"));
			}
			view.setCurrentOffset(0x1002 + first);
			view.setSelectionLength(2 * count);
		});
		final BufferedImage image = paint();
		assertTrue(count(image, Color.YELLOW) > 0);
		final int width = view.getHexViewWidth();
		onEdt(view::dispose);
		return new int[][] { pixels(image, 80, width - 5), pixels(image, 80 + width, 200) };
	}

	@Test
	void selectionInTheAsciiViewMatchesFlippedBytes() throws Exception {
		final byte[] bytes = { 'a', 'b', 'c', 'd', 'e', 'f', 'g' };
		final byte[] shown = { 'd', 'c', 'b', 'a', 'g', 'f', 'e' };

		// "ab" is selected. The hex view shows these bytes at 2 and 3.
		int[][] actual = drawSelection(bytes, true, true, 0, 2);
		assertArrayEquals(drawSelection(bytes, false, true, 0, 2)[1], actual[1]);
		assertArrayEquals(drawSelection(shown, false, false, 2, 2)[0], actual[0]);

		// "e" is selected. The hex view shows it at the end of the incomplete column.
		actual = drawSelection(bytes, true, true, 4, 1);
		assertArrayEquals(drawSelection(bytes, false, true, 4, 1)[1], actual[1]);
		assertArrayEquals(drawSelection(shown, false, false, 6, 1)[0], actual[0]);
	}

	@Test
	void selectionInTheHexViewMatchesFlippedBytes() throws Exception {
		final byte[] bytes = { 'a', 'b', 'c', 'd', 'e', 'f', 'g' };
		final byte[] shown = { 'd', 'c', 'b', 'a', 'g', 'f', 'e' };

		// The first two bytes shown in the hex view are "d" and "c".
		final int[][] actual = drawSelection(bytes, true, false, 3, 2);
		assertArrayEquals(drawSelection(shown, false, false, 0, 2)[0], actual[0]);
		assertArrayEquals(drawSelection(bytes, false, false, 2, 2)[1], actual[1]);
	}

	private int charWidth() {
		return new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).getGraphics().getFontMetrics(view.getFont()).charWidth('0');
	}

	/** Returns the x coordinate of a character in the ASCII view. */
	private int asciiX(final int character) {
		return 20 + 8 * charWidth() + view.getHexViewWidth() + 10 + character * charWidth() + 2;
	}

	@Test
	void clickingInTheAsciiViewReportsTheClickedByteIfBytesAreFlipped() throws Exception {
		open(new Provider(new byte[8]), 0x1000, 300);
		final List<Long> offsets = new ArrayList<Long>();
		onEdt(() -> {
			view.setBytesPerColumn(4);
			view.setFlipBytes(true);
			view.setMenuCreator(offset -> {
				offsets.add(offset);
				return null;
			});
			view.addHexListener((start, length) -> offsets.add(view.getCurrentOffset()));
		});
		final MouseEvent event = new MouseEvent(view, MouseEvent.MOUSE_PRESSED, 0, 0, asciiX(1), 12, 1, true, MouseEvent.BUTTON3);
		onEdt(() -> view.getMouseListeners()[0].mousePressed(event));
		assertEquals(Arrays.asList(0x1001L, 0x1001L), offsets);
	}

	private static final byte[] TEXT = { 'a', 'b', 'c', 'd', 'e', 'f', 'g' };

	/** The order in which flipped columns of four bytes show the text. */
	private static final byte[] FLIPPED_TEXT = { 'd', 'c', 'b', 'a', 'g', 'f', 'e' };

	/** Draws the hex view and the ASCII view in columns of four bytes. */
	private int[][] draw(final byte[] bytes, final boolean flip, final Block setup) throws Exception {
		open(new Provider(bytes), 0x1002, 100);
		onEdt(() -> {
			view.setBytesPerColumn(4);
			view.setFlipBytes(flip);
			setup.run();
		});
		final BufferedImage image = paint();
		final int width = view.getHexViewWidth();
		onEdt(view::dispose);
		return new int[][] { pixels(image, 80, width - 5), pixels(image, 80 + width, 200) };
	}

	@Test
	void rangesColorTheSameBytesInBothViewsIfBytesAreFlipped() throws Exception {
		final int[][] actual = draw(TEXT, true, () -> view.colorize(0, 0x1002, 2, Color.RED, Color.CYAN));
		assertArrayEquals(draw(FLIPPED_TEXT, false, () -> view.colorize(0, 0x1004, 2, Color.RED, Color.CYAN))[0], actual[0]);
		assertArrayEquals(draw(TEXT, false, () -> view.colorize(0, 0x1002, 2, Color.RED, Color.CYAN))[1], actual[1]);
	}

	@Test
	void colormapsColorTheSameBytesInBothViewsIfBytesAreFlipped() throws Exception {
		final IColormap colormap = (offset, value) -> value == 'a' ? ByteColors.of(Color.RED, Color.CYAN)
				: value == 'e' ? ByteColors.of(Color.RED, Color.PINK) : null;
		final int[][] actual = draw(TEXT, true, () -> view.setColormap(colormap));
		assertArrayEquals(draw(FLIPPED_TEXT, false, () -> view.setColormap(colormap))[0], actual[0]);
		assertArrayEquals(draw(TEXT, false, () -> view.setColormap(colormap))[1], actual[1]);
	}

	private void hover(final int x) {
		view.getMouseMotionListeners()[0].mouseMoved(new MouseEvent(view, MouseEvent.MOUSE_MOVED, 0, 0, x, 12, 0, false));
	}

	@Test
	void hoveringHighlightsTheSameByteInBothViewsIfBytesAreFlipped() throws Exception {
		// "a" is the first character but the fourth byte in the hex view.
		int[][] actual = draw(TEXT, true, () -> hover(asciiX(0)));
		assertArrayEquals(draw(FLIPPED_TEXT, false, () -> hover(asciiX(3)))[0], actual[0]);
		assertArrayEquals(draw(TEXT, false, () -> hover(asciiX(0)))[1], actual[1]);

		// The first byte in the hex view is "d".
		actual = draw(TEXT, true, () -> hover(20 + 8 * charWidth() + 12));
		assertArrayEquals(draw(FLIPPED_TEXT, false, () -> hover(20 + 8 * charWidth() + 12))[0], actual[0]);
		assertArrayEquals(draw(TEXT, false, () -> hover(asciiX(3)))[1], actual[1]);
	}

	/** Selects nibbles by their place in the hex view. */
	private void select(final int startNibble, final int length) throws Exception {
		onEdt(() -> {
			view.setSelectionLength(0);
			// Flipping columns of four bytes inverts the lowest two bits.
			view.setCurrentOffset(0x1000 + (view.isFlipBytes() ? startNibble / 2 ^ 3 : startNibble / 2));
			if (startNibble % 2 == 1) {
				view.getActionMap().get("RIGHT").actionPerformed(new ActionEvent(view, 0, "RIGHT"));
			}
			view.setSelectionLength(length);
		});
	}

	private void assertSelection(final long first, final long last, final long length) {
		assertEquals(first, view.getFirstSelectedOffset());
		assertEquals(last - first, view.getSelectedByteCount());
		assertEquals(length, view.getSelectionLength());
	}

	@Test
	void switchingTheViewKeepsTheCaretOnTheSameByteIfBytesAreFlipped() throws Exception {
		open(new Provider(new byte[8]), 0x1000, 300);
		onEdt(() -> {
			view.setBytesPerColumn(4);
			view.setFlipBytes(true);
		});
		assertEquals(0x1003, view.getCurrentOffset());
		press("TAB");
		assertEquals(0x1003, view.getCurrentOffset());
		press("TAB");
		assertEquals(0x1003, view.getCurrentOffset());
	}

	@Test
	void switchingTheViewKeepsTheSelectedBytesIfBytesAreFlipped() throws Exception {
		open(new Provider(new byte[8]), 0x1000, 300);
		onEdt(() -> {
			view.setBytesPerColumn(4);
			view.setFlipBytes(true);
		});
		// The first two bytes in the hex view are the third and fourth byte of the data.
		select(0, 4);
		press("TAB");
		assertSelection(0x1002, 0x1004, 4);
		press("TAB");
		assertSelection(0x1002, 0x1004, 4);

		// The direction of the selection is kept.
		select(4, -4);
		press("TAB");
		assertSelection(0x1002, 0x1004, -4);
		press("TAB");

		// Complete columns are the same in both views.
		select(0, 16);
		press("TAB");
		assertSelection(0x1000, 0x1008, 16);
		press("TAB");

		// Parts of two columns are not next to each other in the ASCII view.
		select(4, 8);
		press("TAB");
		assertEquals(0, view.getSelectionLength());
		assertEquals(0x1005, view.getCurrentOffset());
	}

	@Test
	void switchingToTheAsciiViewKeepsPartlySelectedBytes() throws Exception {
		open(new Provider(new byte[8]), 0x1000, 300);
		select(3, 4);
		press("TAB");
		assertSelection(0x1001, 0x1004, 6);
	}

	@Test
	void theCaretGoesToTheRequestedByteIfBytesAreFlipped() throws Exception {
		// The last column is incomplete.
		open(new Provider(new byte[7]), 0x1002, 300);
		onEdt(() -> {
			view.setBytesPerColumn(4);
			view.setFlipBytes(true);
		});
		for (int view = 0; view < 2; view++) {
			for (long offset = 0x1002; offset < 0x1009; offset++) {
				final long target = offset;
				onEdt(() -> this.view.setCurrentOffset(target));
				assertEquals(target, this.view.getCurrentOffset());
			}
			for (long offset = 0x1002; offset < 0x1009; offset++) {
				final long target = offset;
				onEdt(() -> this.view.gotoOffset(target));
				assertEquals(target, this.view.getCurrentOffset());
			}
			// The caret can be placed behind the last byte.
			onEdt(() -> this.view.setCurrentOffset(0x1009));
			assertEquals(0x1009, this.view.getCurrentOffset());
			press("TAB");
		}
	}

	@Test
	void movingTheCaretClearsTheSelection() throws Exception {
		open(new Provider(new byte[8]), 0x1000, 300);
		select(4, 6);
		onEdt(() -> view.setCurrentOffset(0x1001));
		assertEquals(0, view.getSelectionLength());
		assertEquals(0x1001, view.getCurrentOffset());

		select(4, -4);
		onEdt(() -> view.gotoOffset(0x1003));
		assertEquals(0, view.getSelectionLength());
		assertEquals(0x1003, view.getCurrentOffset());

		// The caret is already there, at the end of the selection.
		select(4, 6);
		onEdt(() -> view.gotoOffset(0x1005));
		assertEquals(0, view.getSelectionLength());
		assertEquals(0x1005, view.getCurrentOffset());

		select(4, 12);
		onEdt(() -> view.gotoOffset(0x1008));
		assertEquals(0, view.getSelectionLength());
		assertEquals(0x1008, view.getCurrentOffset());
	}

	@Test
	void invalidOffsetsKeepTheSelection() throws Exception {
		open(new Provider(new byte[8]), 0x1000, 300);
		select(4, 6);
		onEdt(() -> {
			assertThrows(IllegalArgumentException.class, () -> view.setCurrentOffset(0x1009));
			assertThrows(IllegalArgumentException.class, () -> view.gotoOffset(0x1009));
		});
		assertSelection(0x1002, 0x1005, 6);
	}

	@Test
	void newDataClearsTheSelection() throws Exception {
		open(new Provider(new byte[64]), 0x1000, 300);
		select(4, 100);
		onEdt(() -> view.setData(new Provider(new byte[4])));
		assertSelection(0x1000, 0x1000, 0);
		assertEquals(0x1000, view.getCurrentOffset());

		select(2, 4);
		onEdt(() -> view.clearData());
		assertSelection(0x1000, 0x1000, 0);
	}

	@Test
	void draggingInsideTheOuterRowsDoesNotScroll() throws Exception {
		open(new Provider(new byte[16 * 100]), 0, 150);
		onEdt(() -> view.getMouseWheelListeners()[0].mouseWheelMoved(new MouseWheelEvent(view, 0, 0, 0, 0, 0, 0, false,
				MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, 2)));

		final FontMetrics metrics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).getGraphics().getFontMetrics(view.getFont());
		final int top = 16 - metrics.getAscent();
		final int rows = view.getVisibleBytes() / 16;

		for (final int row : new int[] { 0, rows - 1 }) {
			for (int y = top + row * metrics.getHeight(); y < top + (row + 1) * metrics.getHeight(); y++) {
				mouse(MouseEvent.MOUSE_PRESSED, asciiX(5), y);
				mouse(MouseEvent.MOUSE_DRAGGED, asciiX(9), y);
				assertEquals(32, view.getFirstVisibleOffset(), "y: " + y);
				assertSelection(32 + 16 * row + 5, 32 + 16 * row + 10, 10);
			}
		}
	}

	private void type(final char c, final int modifiers) throws Exception {
		onEdt(() -> view.getKeyListeners()[0].keyPressed(
				new KeyEvent(view, KeyEvent.KEY_PRESSED, 0, modifiers, KeyEvent.getExtendedKeyCodeForChar(c), c)));
	}

	@Test
	void shortcutsDoNotChangeTheData() throws Exception {
		final Provider provider = new Provider(new byte[4]);
		open(provider, 0, 300);
		for (int i = 0; i < 2; i++) {
			type('c', KeyEvent.META_DOWN_MASK);
			type('1', KeyEvent.CTRL_DOWN_MASK);
			type('1', KeyEvent.CTRL_DOWN_MASK | KeyEvent.SHIFT_DOWN_MASK);
			type('f', KeyEvent.CTRL_DOWN_MASK | KeyEvent.ALT_DOWN_MASK);
			if (!System.getProperty("os.name").startsWith("Mac")) {
				type('f', KeyEvent.ALT_DOWN_MASK);
			}
			assertArrayEquals(new byte[4], provider.bytes);
			assertEquals(0, view.getCurrentOffset());
			press("TAB");
		}
	}

	@Test
	void charactersThatNeedModifiersCanBeTyped() throws Exception {
		final Provider provider = new Provider(new byte[4]);
		open(provider, 0, 300);
		press("TAB");
		type('A', KeyEvent.SHIFT_DOWN_MASK);
		type('@', KeyEvent.ALT_GRAPH_DOWN_MASK);
		type('{', KeyEvent.CTRL_DOWN_MASK | KeyEvent.ALT_DOWN_MASK | KeyEvent.ALT_GRAPH_DOWN_MASK);
		// Java 8 on Windows reports AltGr like this.
		type('}', KeyEvent.CTRL_DOWN_MASK | KeyEvent.ALT_DOWN_MASK);
		assertArrayEquals(new byte[] { 'A', '@', '{', '}' }, provider.bytes);
	}

	@Test
	void charactersThatDoNotFitIntoAByteAreIgnored() throws Exception {
		final Provider provider = new Provider(new byte[2]);
		open(provider, 0, 300);
		press("TAB");
		onEdt(() -> view.setSelectionLength(2));
		type('\u0141'); // L with stroke
		type('\u20AC'); // Euro sign
		assertArrayEquals(new byte[2], provider.bytes);
		assertEquals(2, view.getSelectionLength());
		type('\u00E9'); // e with acute
		assertArrayEquals(new byte[] { (byte) 0xE9, 0 }, provider.bytes);
	}

	@Test
	void draggingInTheAsciiViewIncludesTheCharacterUnderTheMouse() throws Exception {
		open(new Provider(new byte[16 + 8]), 0, 300);
		final int row = 12;
		final int lastRow = row + new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).getGraphics().getFontMetrics(view.getFont()).getHeight();

		mouse(MouseEvent.MOUSE_PRESSED, asciiX(5), row);
		mouse(MouseEvent.MOUSE_DRAGGED, asciiX(5) + 1, row);
		assertSelection(5, 5, 0); // An imprecise click
		mouse(MouseEvent.MOUSE_DRAGGED, asciiX(5) + charWidth() / 2 + 1, row);
		assertSelection(5, 6, 2);
		mouse(MouseEvent.MOUSE_DRAGGED, asciiX(9), row);
		assertSelection(5, 10, 10);
		mouse(MouseEvent.MOUSE_DRAGGED, asciiX(5), row);
		assertSelection(5, 5, 0);
		mouse(MouseEvent.MOUSE_DRAGGED, asciiX(2), row);
		assertSelection(2, 5, -6);

		// Beside the row
		mouse(MouseEvent.MOUSE_DRAGGED, asciiX(20), row);
		assertSelection(5, 16, 22);
		mouse(MouseEvent.MOUSE_DRAGGED, asciiX(0) - 50, row);
		assertSelection(0, 5, -10);

		// The end of the data and the empty area behind it
		mouse(MouseEvent.MOUSE_DRAGGED, asciiX(7), lastRow);
		assertSelection(5, 24, 38);
		mouse(MouseEvent.MOUSE_DRAGGED, asciiX(12), lastRow);
		assertSelection(5, 24, 38);
		mouse(MouseEvent.MOUSE_DRAGGED, asciiX(3), 200);
		assertSelection(5, 24, 38);
	}

	@Test
	void draggingFromOutsideTheTextSelectsNothing() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		mouse(MouseEvent.MOUSE_PRESSED, asciiX(5), 12);
		mouse(MouseEvent.MOUSE_PRESSED, asciiX(20), 12);
		mouse(MouseEvent.MOUSE_DRAGGED, asciiX(22), 12);
		assertEquals(0, view.getSelectionLength());
	}

	@Test
	void typingPastTheBottomScrolls() throws Exception {
		open(new Provider(new byte[16 * 100]), 0, 150);
		for (int i = 0; i < 2; i++) {
			final long first = view.getFirstVisibleOffset();
			final long next = first + view.getVisibleBytes();
			onEdt(() -> view.setCurrentOffset(next - 1));
			assertEquals(first, view.getFirstVisibleOffset());
			type('1');
			type('2');
			if (i == 0) {
				assertEquals(next, view.getCurrentOffset());
			}
			assertEquals(first + 16, view.getFirstVisibleOffset());
			press("TAB");
		}
	}

	@Test
	void theCaretAndTheSelectionStayInsideShrinkingData() throws Exception {
		final int[] size = { 64 };
		final IDataChangedListener[] listener = new IDataChangedListener[1];
		final Provider provider = new Provider(new byte[64]) {
			public long getDataLength() {
				return size[0];
			}

			public void addListener(final IDataChangedListener newListener) {
				listener[0] = newListener;
			}
		};
		open(provider, 0, 300);
		final List<Long> notified = new ArrayList<Long>();
		onEdt(() -> {
			view.setCurrentOffset(10);
			view.setSelectionLength(40);
			view.addHexListener((start, selected) -> notified.add(selected));
			listener[0].dataChanged();
		});
		assertSelection(10, 30, 40);
		assertEquals(0, notified.size());

		size[0] = 20;
		onEdt(() -> listener[0].dataChanged());
		assertSelection(10, 20, 20);
		assertEquals(Arrays.asList(10L), notified);

		size[0] = 5;
		onEdt(() -> listener[0].dataChanged());
		assertSelection(5, 5, 0);
		assertEquals(5, view.getCurrentOffset());
		paint();
	}

	@Test
	void changingTheBytesPerRowKeepsTheVisibleData() throws Exception {
		open(new Provider(new byte[6400]), 0, 150);
		onEdt(() -> view.gotoOffset(1600));
		for (final int bytesPerRow : new int[] { 32, 8, 16 }) {
			onEdt(() -> view.setBytesPerRow(bytesPerRow));
			final long first = view.getFirstVisibleOffset();
			assertTrue(first <= 1600 && 1600 < first + view.getVisibleBytes(), bytesPerRow + " per row: " + first);
		}

		// Do not scroll to a caret that was not visible before.
		onEdt(() -> {
			view.setCurrentOffset(0);
			view.getMouseWheelListeners()[0].mouseWheelMoved(new MouseWheelEvent(view, 0, 0, 0, 0, 0, 0, false,
					MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, 100));
			view.setBytesPerRow(32);
		});
		assertEquals(1600, view.getFirstVisibleOffset());
	}

	private JScrollBar horizontalScrollBar() {
		return (JScrollBar) view.getComponent(1);
	}

	private void resize(final int width) throws Exception {
		onEdt(() -> {
			view.setSize(width, 300);
			view.doLayout();
		});
		onEdt(() -> { }); // Let the resize event arrive.
		paint();
	}

	@Test
	void resizingKeepsTheHorizontalScrollPosition() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		resize(300);
		onEdt(() -> horizontalScrollBar().setValue(20));
		resize(301);
		assertEquals(20, horizontalScrollBar().getValue());
	}

	@Test
	void theRightEdgeCanBeReached() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		for (int width = 300; width < 310; width++) {
			resize(width);
			onEdt(() -> horizontalScrollBar().setValue(1000));
			final int right = asciiX(16) - 2 - horizontalScrollBar().getValue() * charWidth();
			assertTrue(right <= width - view.getComponent(0).getWidth(), "width " + width + ": " + right);
		}
	}

	@Test
	void theHorizontalScrollBarFollowsTheLayout() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		resize(asciiX(16) + 25);
		assertFalse(horizontalScrollBar().isEnabled());

		onEdt(() -> view.setAddressMode(JHexView.AddressMode.BIT64));
		assertTrue(horizontalScrollBar().isEnabled());
		onEdt(() -> view.setAddressMode(JHexView.AddressMode.BIT32));
		assertFalse(horizontalScrollBar().isEnabled());

		onEdt(() -> view.setBytesPerColumn(1));
		assertTrue(horizontalScrollBar().isEnabled());
		onEdt(() -> view.setBytesPerColumn(2));
		assertFalse(horizontalScrollBar().isEnabled());

		onEdt(() -> view.setColumnSpacing(20));
		assertTrue(horizontalScrollBar().isEnabled());
		onEdt(() -> view.setColumnSpacing(4));
		assertFalse(horizontalScrollBar().isEnabled());

		onEdt(() -> view.setHexViewWidth(600));
		assertTrue(horizontalScrollBar().isEnabled());
	}

	/** Returns the x coordinate of a nibble in the hex view. */
	private int hexX(final int nibble) {
		return 20 + 8 * charWidth() + 10 + nibble * charWidth()
				+ nibble / (2 * view.getBytesPerColumn()) * view.getColumnSpacing() + 2;
	}

	@Test
	void incompleteColumnsAtTheEndOfARowWork() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		final int rowHeight = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).getGraphics().getFontMetrics(view.getFont()).getHeight();

		// The last one has columns that are larger than a row.
		for (final int[] layout : new int[][] { { 10, 4 }, { 7, 2 }, { 2, 4 } }) {
			onEdt(() -> {
				view.setBytesPerRow(16);
				view.setBytesPerColumn(layout[1]);
				view.setBytesPerRow(layout[0]);
				view.setCurrentOffset(0);
			});
			final String name = Arrays.toString(layout);

			for (int i = 0; i < 2 * layout[0]; i++) {
				mouse(MouseEvent.MOUSE_PRESSED, hexX(i), 12 + rowHeight);
				assertEquals(layout[0] + i / 2, view.getCurrentOffset(), name + " nibble " + i);
			}
			assertTrue(hexX(2 * layout[0] - 1) + charWidth() <= 20 + 8 * charWidth() + view.getHexViewWidth(), name);

			// All rows contain the same bytes and have to look the same.
			final BufferedImage image = paint();
			final int width = view.getHexViewWidth() - 5;
			final int top = 16 - (rowHeight - 3);
			assertArrayEquals(image.getRGB(80, top, width, rowHeight, null, 0, width),
					image.getRGB(80, top + rowHeight, width, rowHeight, null, 0, width), name);
		}
	}

	@Test
	void everythingFitsIntoThePreferredWidth() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		for (final int bytesPerRow : new int[] { 8, 16, 32 }) {
			onEdt(() -> view.setBytesPerRow(bytesPerRow));
			resize(view.getPreferredSize().width);
			assertFalse(horizontalScrollBar().isEnabled(), bytesPerRow + " per row");
			assertTrue(view.getWidth() - view.getComponent(0).getWidth() - asciiX(bytesPerRow) < 3 * charWidth(), bytesPerRow + " per row");
		}
		onEdt(() -> view.setHexViewWidth(600));
		resize(view.getPreferredSize().width);
		assertFalse(horizontalScrollBar().isEnabled());
	}

	@Test
	void theHexViewWidthCanBeSetBeforeTheFirstPaint() throws Exception {
		onEdt(() -> {
			view = new JHexView();
			view.setSize(800, 300);
			view.setHexViewWidth(400);
		});
		paint();
		assertEquals(400, view.getHexViewWidth());

		// Other changes of the layout calculate the width again.
		onEdt(() -> view.setFontSize(20));
		paint();
		assertTrue(view.getHexViewWidth() != 400);
	}

	/** Data that is only available after it was loaded. */
	private static class LoadingProvider extends Provider {
		volatile boolean loaded = false;
		volatile boolean loading;

		LoadingProvider(final boolean loading) {
			super(new byte[64]);
			this.loading = loading;
		}

		public boolean hasData(final long start, final int size) {
			return loaded;
		}

		public boolean keepTrying() {
			return loading;
		}
	}

	/** Waits until the view has checked again if the data is available. */
	private static void waitForCheck() throws Exception {
		Thread.sleep(1200);
		onEdt(() -> { });
	}

	@Test
	void newDataIsShownIfThePreviousDataWasMissing() throws Exception {
		open(new LoadingProvider(false), 0, 300);
		waitForCheck(); // The provider gives up.
		assertEquals(DefinitionStatus.UNDEFINED, view.getDefinitionStatus());

		onEdt(() -> view.setData(new Provider(new byte[64])));
		paint();
		assertEquals(DefinitionStatus.DEFINED, view.getDefinitionStatus());
		assertTrue(view.isEnabled());
	}

	@Test
	void newDataStaysUndefinedIfTheProgramWantsIt() throws Exception {
		open(new LoadingProvider(true), 0, 300);
		onEdt(() -> {
			view.setDefinitionStatus(DefinitionStatus.UNDEFINED);
			view.setData(new Provider(new byte[64]));
		});
		waitForCheck();
		assertEquals(DefinitionStatus.UNDEFINED, view.getDefinitionStatus());
	}

	@Test
	void aViewDisabledByTheProgramStaysDisabledWhenDataArrives() throws Exception {
		final LoadingProvider provider = new LoadingProvider(true);
		open(provider, 0, 300);
		onEdt(() -> view.setEnabled(false));
		provider.loaded = true;
		waitForCheck();
		assertEquals(DefinitionStatus.DEFINED, view.getDefinitionStatus());
		assertFalse(view.isEnabled());

		// The same if it was disabled before the data was missing
		provider.loaded = false;
		paint();
		assertEquals(DefinitionStatus.UNDEFINED, view.getDefinitionStatus());
		provider.loaded = true;
		waitForCheck();
		assertEquals(DefinitionStatus.DEFINED, view.getDefinitionStatus());
		assertFalse(view.isEnabled());
	}

	@Test
	void aViewStaysEnabledWhileDataIsMissing() throws Exception {
		final LoadingProvider provider = new LoadingProvider(true);
		open(provider, 0, 300);
		assertTrue(view.isEnabled());
		provider.loaded = true;
		waitForCheck();
		assertEquals(DefinitionStatus.DEFINED, view.getDefinitionStatus());
		assertTrue(view.isEnabled());
	}

	@Test
	void listenersCanBeRemovedWhileTheyAreNotified() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		final List<String> calls = new ArrayList<String>();
		final IHexViewListener once = new IHexViewListener() {
			public void selectionChanged(final long start, final long length) {
				calls.add("once");
				view.removeHexListener(this);
			}
		};
		onEdt(() -> {
			view.addHexListener(once);
			view.addHexListener((start, length) -> calls.add("always"));
			view.addHexListener((start, length) -> calls.add("always"));
			view.setSelectionLength(2);
		});
		assertEquals(Arrays.asList("once", "always", "always"), calls);
		onEdt(() -> view.setSelectionLength(4));
		assertEquals(5, calls.size());
	}

	@Test
	void theHoverHighlightDisappearsWhenTheMouseLeaves() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		resize(300); // Scrolled horizontally, the text reaches the left edge.
		onEdt(() -> horizontalScrollBar().setValue(20));
		final BufferedImage before = paint();
		onEdt(() -> hover(5));
		assertFalse(Arrays.equals(pixels(before, 0, 280), pixels(paint(), 0, 280)));
		onEdt(() -> view.getMouseListeners()[0].mouseExited(new MouseEvent(view, MouseEvent.MOUSE_EXITED, 0, 0, -1, 12, 0, false)));
		assertArrayEquals(pixels(before, 0, 280), pixels(paint(), 0, 280));
	}

	private long rightClick(final int x) throws Exception {
		final long[] offset = { -1 };
		onEdt(() -> {
			view.setMenuCreator(clicked -> {
				offset[0] = clicked;
				return null;
			});
			view.getMouseListeners()[0].mousePressed(
					new MouseEvent(view, MouseEvent.MOUSE_PRESSED, 0, 0, x, 12, 1, true, MouseEvent.BUTTON3));
			// The mouse often moves a bit during a click.
			view.getMouseMotionListeners()[0].mouseDragged(
					new MouseEvent(view, MouseEvent.MOUSE_DRAGGED, 0, MouseEvent.BUTTON3_DOWN_MASK, x + 1, 12, 1, false, MouseEvent.BUTTON3));
		});
		return offset[0];
	}

	@Test
	void rightClickingInsideTheSelectionKeepsIt() throws Exception {
		open(new Provider(new byte[16]), 0x1000, 300);
		for (int i = 0; i < 2; i++) {
			// Selected forwards, backwards and clicked in both views
			select(4, 8);
			assertEquals(0x1003, rightClick(hexX(6)));
			assertSelection(0x1002, 0x1006, 8);
			assertEquals(0x1004, rightClick(asciiX(4)));
			assertSelection(0x1002, 0x1006, 8);
			select(12, -8);
			assertEquals(0x1002, rightClick(hexX(4)));
			assertSelection(0x1002, 0x1006, -8);
			press("TAB");
		}
	}

	@Test
	void clickingElsewhereClearsTheSelection() throws Exception {
		open(new Provider(new byte[16]), 0x1000, 300);
		select(4, 8);
		assertEquals(0x1006, rightClick(hexX(12)));
		assertSelection(0x1006, 0x1006, 0);
		select(4, 8);
		assertEquals(0x1001, rightClick(asciiX(1)));
		assertSelection(0x1001, 0x1001, 0);

		// The left button always starts a new selection, also after a right-click.
		select(4, 8);
		rightClick(hexX(6));
		mouse(MouseEvent.MOUSE_PRESSED, hexX(6), 12);
		assertSelection(0x1003, 0x1003, 0);
		mouse(MouseEvent.MOUSE_DRAGGED, hexX(10), 12);
		assertSelection(0x1003, 0x1005, 4);
	}

	@Test
	void rightClickingUsesTheHighlightedBytesIfBytesAreFlipped() throws Exception {
		open(new Provider(new byte[8]), 0x1000, 300);
		onEdt(() -> {
			view.setBytesPerColumn(4);
			view.setFlipBytes(true);
		});
		// The first two bytes in the hex view are the third and fourth byte of the data.
		select(0, 4);
		assertEquals(0x1003, rightClick(hexX(0)));
		assertEquals(4, view.getSelectionLength());
		assertEquals(0x1002, rightClick(asciiX(2)));
		assertEquals(4, view.getSelectionLength());
		assertEquals(0x1000, rightClick(asciiX(0)));
		assertEquals(0, view.getSelectionLength());
	}

	private static Object field(final Object object, final String name) throws Exception {
		final Field field = object.getClass().getDeclaredField(name);
		field.setAccessible(true);
		return field.get(object);
	}

	private boolean isCaretBlinking() throws Exception {
		return ((Timer) field(field(view, "m_caret"), "m_timer")).isRunning();
	}

	@Test
	void theCaretOnlyBlinksInsideAWindow() throws Exception {
		// Running timers keep the program alive after its windows are closed.
		open(new Provider(new byte[16]), 0, 100);
		assertFalse(isCaretBlinking());
		for (int i = 0; i < 2; i++) {
			onEdt(view::addNotify);
			assertTrue(isCaretBlinking());
			onEdt(view::removeNotify);
			assertFalse(isCaretBlinking());
		}
	}

	@Test
	void waitingForDataPausesOutsideOfAWindow() throws Exception {
		open(new Provider(new byte[16]) {
			@Override
			public boolean hasData(final long start, final int size) {
				return false;
			}

			@Override
			public boolean keepTrying() {
				return true;
			}
		}, 0, 100);
		final Timer timer = (Timer) field(view, "m_updateTimer");
		assertTrue(timer.isRunning());
		onEdt(view::addNotify);
		onEdt(view::removeNotify);
		assertFalse(timer.isRunning());
		onEdt(view::addNotify);
		assertTrue(timer.isRunning());
		onEdt(view::removeNotify);
	}

	/** Returns whether changing the data makes the view redraw itself. */
	private boolean isRedrawnAfterChanging(final IDataProvider provider) throws Exception {
		final boolean[] redrawn = new boolean[1];
		onEdt(() -> {
			RepaintManager.setCurrentManager(new RepaintManager() {
				@Override
				public void addDirtyRegion(final JComponent component, final int x, final int y, final int w, final int h) {
					redrawn[0] |= component == view;
				}
			});
			try {
				provider.setData(0, new byte[] { 1 });
			} finally {
				RepaintManager.setCurrentManager(null);
			}
		});
		return redrawn[0];
	}

	@Test
	void changingSimpleDataRedrawsTheView() throws Exception {
		final IDataProvider provider = new SimpleDataProvider(new byte[16]);
		open(provider, 0, 100);
		assertTrue(isRedrawnAfterChanging(provider));
		onEdt(view::dispose);
		assertFalse(isRedrawnAfterChanging(provider));
	}

	/** Bytes whose values are their positions. */
	private static byte[] numbers(final int count) {
		final byte[] bytes = new byte[count];
		for (int i = 0; i < count; i++) {
			bytes[i] = (byte) i;
		}
		return bytes;
	}

	@Test
	void selectionsAreCountedInBytes() throws Exception {
		open(new Provider(numbers(100)), 0x1000, 300);
		final List<String> events = new ArrayList<String>();
		onEdt(() -> view.addHexListener((offset, byteCount) -> events.add(Long.toHexString(offset) + "+" + byteCount)));

		onEdt(() -> view.setSelection(0x1003, 2));
		assertEquals(0x1003, view.getFirstSelectedOffset());
		assertEquals(2, view.getSelectedByteCount());
		assertArrayEquals(new byte[] { 3, 4 }, view.getSelectedBytes());
		assertEquals(0x1005, view.getCurrentOffset());

		onEdt(view::clearSelection);
		assertArrayEquals(new byte[0], view.getSelectedBytes());
		assertEquals(0x1005, view.getCurrentOffset());
		onEdt(view::clearSelection); // Nothing changes.

		press("RIGHT"); // The second digit of the byte.
		press("DOWN");
		assertEquals(Arrays.asList("1003+2", "1005+0", "1005+0", "1015+0"), events);

		// Half a byte counts as a byte. The direction does not matter.
		select(5, 2);
		assertArrayEquals(new byte[] { 2, 3 }, view.getSelectedBytes());
		select(7, -2);
		assertArrayEquals(new byte[] { 2, 3 }, view.getSelectedBytes());
		assertEquals(0x1002, view.getFirstSelectedOffset());

		onEdt(() -> view.setSelection(0x1000, 100));
		assertArrayEquals(numbers(100), view.getSelectedBytes());
	}

	@Test
	void invalidSelectionsAreRejected() throws Exception {
		open(new Provider(new byte[8]), 0x1000, 300);
		onEdt(() -> {
			view.setSelection(0x1002, 3);
			assertThrows(IllegalArgumentException.class, () -> view.setSelection(0xFFF, 1));
			assertThrows(IllegalArgumentException.class, () -> view.setSelection(0x1009, 0));
			assertThrows(IllegalArgumentException.class, () -> view.setSelection(0x1006, 3));
			assertThrows(IllegalArgumentException.class, () -> view.setSelection(0x1006, Long.MAX_VALUE));
			assertThrows(IllegalArgumentException.class, () -> view.setSelection(0x1006, -1));
		});
		assertSelection(0x1002, 0x1005, 6);
		onEdt(() -> {
			view.clearData();
			assertThrows(IllegalStateException.class, () -> view.setSelection(0x1000, 0));
		});
		assertArrayEquals(new byte[0], view.getSelectedBytes());
	}

	@Test
	void selectionsUseRealOffsetsIfBytesAreFlipped() throws Exception {
		open(new Provider(numbers(10)), 0x1000, 300);
		onEdt(() -> {
			view.setBytesPerColumn(4);
			view.setFlipBytes(true);
		});

		// All selections are possible, also with the incomplete last column.
		for (int tabs = 0; tabs < 2; tabs++) {
			for (int first = 0; first < 10; first++) {
				for (int count = 1; first + count <= 10; count++) {
					final int from = first;
					final int size = count;
					onEdt(() -> view.setSelection(0x1000 + from, size));
					assertEquals(0x1000 + from, view.getFirstSelectedOffset());
					assertEquals(size, view.getSelectedByteCount());
					assertArrayEquals(Arrays.copyOfRange(numbers(10), from, from + size), view.getSelectedBytes());
				}
			}
			press("TAB");
		}
	}

	@Test
	void bytesThatAreNotNextToEachOtherCanBeSelectedIfBytesAreFlipped() throws Exception {
		open(new Provider(numbers(8)), 0x1000, 300);
		onEdt(() -> {
			view.setBytesPerColumn(4);
			view.setFlipBytes(true);
		});
		// The hex view shows 3 2 1 0 7 6 5 4.
		select(4, 8);
		assertEquals(0x1000, view.getFirstSelectedOffset());
		assertEquals(4, view.getSelectedByteCount());
		assertArrayEquals(new byte[] { 0, 1, 6, 7 }, view.getSelectedBytes());
	}

	@Test
	void selectingScrollsToTheFirstByte() throws Exception {
		open(new Provider(5000000000L), 0, 150);
		onEdt(() -> view.setSelection(4000000000L, 3000));
		final long first = view.getFirstVisibleOffset();
		assertTrue(first <= 4000000000L && 4000000000L < first + view.getVisibleBytes(), "first visible: " + first);
		assertEquals(3000, view.getSelectedBytes().length);

		// The row right below the visible ones.
		final long next = first + view.getVisibleBytes();
		onEdt(() -> view.setSelection(next, 1));
		assertEquals(next, view.getFirstVisibleOffset());

		onEdt(() -> view.setSelection(0, 5000000000L));
		assertEquals(5000000000L, view.getSelectedByteCount());
		assertThrows(IllegalStateException.class, view::getSelectedBytes);
	}

	@Test
	void dataIsShownWithoutFurtherSettings() throws Exception {
		final byte[] bytes = numbers(32);
		onEdt(() -> {
			view = new JHexView();
			view.setSize(800, 300);
			view.doLayout();
			view.setData(bytes, 0x400000);
		});
		onEdt(() -> { });
		paint();
		assertEquals(DefinitionStatus.DEFINED, view.getDefinitionStatus());
		assertTrue(view.isEnabled());
		assertEquals(0x400000, view.getFirstVisibleOffset());
		assertEquals(0x400020, view.getLastOffset());

		onEdt(() -> view.gotoOffset(0x400010));
		type('a');
		assertEquals((byte) 0xA0, bytes[0x10]);
		press("TAB");
		type('x');
		assertEquals('x', bytes[0x10]);

		// The base address is kept unless a new one is passed.
		onEdt(() -> view.setData(new byte[4]));
		assertEquals(0x400004, view.getLastOffset());
		onEdt(() -> {
			assertThrows(IllegalArgumentException.class, () -> view.setData(new byte[8], -1));
			assertThrows(NullPointerException.class, () -> view.setData((byte[]) null, 0));
		});
		assertEquals(0x400004, view.getLastOffset());
	}

	@Test
	void newDataDoesNotEnableADisabledView() throws Exception {
		onEdt(() -> {
			view = new JHexView();
			view.setEnabled(false);
			view.setDefinitionStatus(DefinitionStatus.UNDEFINED);
			view.setData(new byte[4]);
		});
		assertFalse(view.isEnabled());
		assertEquals(DefinitionStatus.UNDEFINED, view.getDefinitionStatus());
	}

	@Test
	void aViewWithoutDataIgnoresInput() throws Exception {
		open(null, 0, 300);
		for (int i = 0; i < 2; i++) {
			mouse(MouseEvent.MOUSE_PRESSED, 200, 12);
			mouse(MouseEvent.MOUSE_DRAGGED, 250, 40);
			hover(200);
			wheel(2);
			type('1');
			for (final String key : new String[] { "LEFT", "RIGHT", "UP", "DOWN", "PAGE_UP", "PAGE_DOWN", "TAB" }) {
				press(key);
			}
			paint();
			assertEquals(0, view.getCurrentOffset());
			assertEquals(0, view.getSelectedByteCount());

			onEdt(() -> {
				view.setData(new byte[4]);
				view.clearData();
			});
		}
	}

	@Test
	void colorRulesGetTheOffsetAndTheUnsignedValue() throws Exception {
		for (final boolean flip : new boolean[] { false, true }) {
			final byte[] bytes = new byte[16 * 100];
			for (int i = 0; i < bytes.length; i++) {
				bytes[i] = (byte) (i * 7);
			}
			open(null, 0, 150);
			final Set<Long> offsets = new HashSet<Long>();
			final List<String> wrong = new ArrayList<String>();
			onEdt(() -> {
				view.setBytesPerColumn(4);
				view.setFlipBytes(flip);
				view.setData(bytes, 0x1000);
				view.setColormap((offset, value) -> {
					offsets.add(offset);
					if (value != (offset - 0x1000) * 7 % 256) {
						wrong.add(offset + ": " + value);
					}
					return null;
				});
				view.gotoOffset(0x1000 + 16 * 50); // The rule gets real offsets after scrolling, too.
			});
			offsets.clear();
			paint();
			assertEquals(new ArrayList<String>(), wrong);
			assertEquals(view.getVisibleBytes(), offsets.size());
			assertTrue(offsets.contains(view.getFirstVisibleOffset()));
			onEdt(view::dispose);
		}
	}

	@Test
	void undefinedDataIsNotColored() throws Exception {
		open(new Provider(new byte[16]), 0, 100);
		onEdt(() -> {
			view.setColormap((offset, value) -> ByteColors.background(Color.CYAN));
			view.setDefinitionStatus(DefinitionStatus.UNDEFINED);
		});
		assertEquals(0, count(paint(), Color.CYAN));
	}

	/** Returns whether the offsets have 16 digits, by the space they need. */
	private boolean hasLongOffsets(final int hexViewWidth) {
		final int asciiViewWidth = 10 + 16 * charWidth() + 10;
		final int offsetViewWidth = view.getPreferredSize().width - hexViewWidth - asciiViewWidth
				- verticalScrollBar().getPreferredSize().width;
		assertEquals(0, (offsetViewWidth - 20) % (8 * charWidth()));
		return (offsetViewWidth - 20) / charWidth() == 16;
	}

	@Test
	void offsetsGetMoreDigitsIfTheyDoNotFit() throws Exception {
		final long limit = 1L << 32;
		open(new Provider(new byte[64]), 0, 300);
		final int hexViewWidth = view.getHexViewWidth();
		assertFalse(hasLongOffsets(hexViewWidth));

		onEdt(() -> view.setBaseAddress(limit));
		assertTrue(hasLongOffsets(hexViewWidth));
		onEdt(() -> view.setBaseAddress(0x1000));
		assertFalse(hasLongOffsets(hexViewWidth));

		// The empty rows after the data must fit, too.
		onEdt(() -> view.setBaseAddress(limit - 64));
		assertTrue(hasLongOffsets(hexViewWidth));
		onEdt(() -> view.setBaseAddress(Long.MAX_VALUE - 64));
		assertTrue(hasLongOffsets(hexViewWidth));

		onEdt(() -> view.setBaseAddress(0));
		onEdt(() -> view.setData(new Provider(limit + 1)));
		assertTrue(hasLongOffsets(hexViewWidth));
		assertEquals(JHexView.AddressMode.AUTO, view.getAddressMode());

		// The program can choose.
		onEdt(() -> view.setAddressMode(JHexView.AddressMode.BIT32));
		assertFalse(hasLongOffsets(hexViewWidth));
		onEdt(() -> view.setData(new Provider(new byte[64])));
		onEdt(() -> view.setAddressMode(JHexView.AddressMode.BIT64));
		assertTrue(hasLongOffsets(hexViewWidth));
	}

	@Test
	void offsetsGetMoreDigitsIfTheDataGrows() throws Exception {
		final long[] size = { 64 };
		final class Growing extends AbstractDataProvider {
			@Override
			public byte[] getData(final long offset, final int length) {
				return new byte[length];
			}

			@Override
			public long getDataLength() {
				return size[0];
			}
		}
		final Growing provider = new Growing();
		open(provider, 0, 300);
		final int hexViewWidth = view.getHexViewWidth();
		assertFalse(hasLongOffsets(hexViewWidth));
		size[0] = 1L << 33;
		onEdt(provider::notifyDataChanged);
		assertTrue(hasLongOffsets(hexViewWidth));
	}

	@Test
	void rangesAreColoredOnLevelZeroByDefault() throws Exception {
		open(new Provider(new byte[16]), 0, 100);
		onEdt(() -> {
			view.colorize(1, 0, 16, null, Color.PINK);
			view.colorize(0, 16, null, Color.CYAN);
		});
		BufferedImage image = paint();
		assertTrue(count(image, Color.CYAN) > 0);
		assertEquals(0, count(image, Color.PINK));

		onEdt(() -> view.uncolorize(0, 16));
		image = paint();
		assertEquals(0, count(image, Color.CYAN));
		assertTrue(count(image, Color.PINK) > 0);
	}

	@Test
	void invalidLevelsAreRejected() throws Exception {
		open(new Provider(new byte[16]), 0, 100);
		for (final int level : new int[] { -1, 10 }) {
			assertThrows(IllegalArgumentException.class, () -> view.colorize(level, 0, 1, null, null));
			assertThrows(IllegalArgumentException.class, () -> view.uncolorize(level, 0, 1));
			assertThrows(IllegalArgumentException.class, () -> view.uncolorizeAll(level));
		}
	}

	@Test
	void onlyHexDigitsChangeTheDataInTheHexView() throws Exception {
		final byte[] bytes = new byte[2];
		open(new Provider(bytes), 0, 300);
		for (final char c : new char[] { 'g', 'Z', ' ', '-', KeyEvent.CHAR_UNDEFINED }) {
			type(c);
		}
		assertArrayEquals(new byte[2], bytes);
		assertEquals(0, view.getCurrentOffset());
		for (final char c : "aF09".toCharArray()) {
			type(c);
		}
		assertArrayEquals(new byte[] { (byte) 0xAF, 0x09 }, bytes);
	}

	@Test
	void undefinedDataCanNotBeEdited() throws Exception {
		final byte[] bytes = new byte[4];
		open(new Provider(bytes), 0, 300);
		onEdt(() -> view.setDefinitionStatus(DefinitionStatus.UNDEFINED));
		for (int i = 0; i < 2; i++) {
			type('A');
			assertArrayEquals(new byte[4], bytes);
			assertEquals(0, view.getCurrentOffset());
			press("TAB");
		}
		onEdt(() -> view.setDefinitionStatus(DefinitionStatus.DEFINED));
		type('A');
		assertEquals((byte) 0xA0, bytes[0]);
	}

	/** Data of which only a part is available. */
	private static class PartialProvider extends AbstractDataProvider {
		final byte[] bytes = new byte[16000];
		volatile int available = 8000;

		@Override
		public byte[] getData(final long offset, final int length) {
			assertTrue(hasData(offset, length), "missing: " + offset);
			return Arrays.copyOfRange(bytes, (int) offset, (int) offset + length);
		}

		@Override
		public long getDataLength() {
			return bytes.length;
		}

		@Override
		public boolean hasData(final long offset, final int length) {
			return offset + length <= available;
		}

		@Override
		public boolean isEditable() {
			return true;
		}

		@Override
		public void setData(final long offset, final byte[] data) {
			System.arraycopy(data, 0, bytes, (int) offset, data.length);
			notifyDataChanged();
		}
	}

	@Test
	void missingDataCanNotBeEdited() throws Exception {
		for (int i = 0; i < 2; i++) {
			final PartialProvider provider = new PartialProvider();
			open(provider, 0, 300);
			if (i == 1) {
				press("TAB");
			}
			onEdt(() -> view.setCurrentOffset(12000));
			onEdt(() -> verticalScrollBar().setValue(0)); // The caret stays where it is.
			paint();
			assertEquals(DefinitionStatus.DEFINED, view.getDefinitionStatus());
			type('A');
			assertArrayEquals(new byte[16000], provider.bytes);

			// The missing data is shown and requested.
			assertEquals(12000, view.getCurrentOffset());
			assertEquals(12000, view.getFirstVisibleOffset());
			paint();
			assertEquals(DefinitionStatus.UNDEFINED, view.getDefinitionStatus());
			onEdt(view::dispose);
		}
	}

	@Test
	void availableDataIsShownAfterScrollingAwayFromMissingData() throws Exception {
		open(new PartialProvider(), 0, 300);
		for (final boolean wheel : new boolean[] { false, true }) {
			onEdt(() -> verticalScrollBar().setValue(700));
			paint();
			assertEquals(DefinitionStatus.UNDEFINED, view.getDefinitionStatus());
			waitForCheck(); // The provider gives up.

			// Other missing data
			onEdt(() -> verticalScrollBar().setValue(800));
			paint();
			assertEquals(DefinitionStatus.UNDEFINED, view.getDefinitionStatus());

			if (wheel) {
				wheel(-700);
			}
			else {
				onEdt(() -> verticalScrollBar().setValue(0));
			}
			paint();
			assertEquals(DefinitionStatus.DEFINED, view.getDefinitionStatus());
			assertTrue(view.isEnabled());
		}
	}

	@Test
	void missingDataIsShownWhenTheProviderReportsIt() throws Exception {
		final PartialProvider provider = new PartialProvider();
		open(provider, 0, 300);
		onEdt(() -> view.gotoOffset(12000));
		paint();
		waitForCheck(); // The provider gives up.
		onEdt(provider::notifyDataChanged);
		assertEquals(DefinitionStatus.UNDEFINED, view.getDefinitionStatus());
		provider.available = 16000;
		onEdt(provider::notifyDataChanged);
		assertEquals(DefinitionStatus.DEFINED, view.getDefinitionStatus());
		assertTrue(view.isEnabled());
	}

	@Test
	void otherMissingDataIsRequestedAfterTheProviderGaveUp() throws Exception {
		final PartialProvider provider = new PartialProvider();
		open(provider, 0, 300);
		onEdt(view::addNotify);
		onEdt(() -> view.gotoOffset(12000));
		paint();
		waitForCheck();
		final Timer timer = (Timer) field(view, "m_updateTimer");
		assertFalse(timer.isRunning());
		onEdt(() -> verticalScrollBar().setValue(800));
		assertTrue(timer.isRunning());
		onEdt(view::removeNotify);

		// A running timer would keep the program alive.
		onEdt(provider::notifyDataChanged);
		assertFalse(timer.isRunning());
	}

	@Test
	void theProgramKeepsControlOverUndefinedData() throws Exception {
		open(new PartialProvider(), 0, 300);
		onEdt(() -> {
			view.setDefinitionStatus(DefinitionStatus.UNDEFINED);
			verticalScrollBar().setValue(10);
		});
		wheel(1);
		assertEquals(DefinitionStatus.UNDEFINED, view.getDefinitionStatus());
	}

	@Test
	void largeFontsAreNotCutOff() throws Exception {
		for (final int size : new int[] { 12, 30, 60 }) {
			open(new Provider(new byte[64]), 0, 300);
			onEdt(() -> view.setFontSize(size));
			final BufferedImage image = paint();
			final int left = 20 + 8 * charWidth() + 5;
			for (int x = left; x < 780; x++) {
				assertTrue(image.getRGB(x, 0) == Color.WHITE.getRGB() || image.getRGB(x, 0) == Color.BLACK.getRGB()
						&& image.getRGB(x, 1) == Color.BLACK.getRGB() && image.getRGB(x, 200) == Color.BLACK.getRGB(),
						"size " + size + " x " + x);
			}
			onEdt(view::dispose);
		}
	}

	private void mouse(final int id, final int x, final int y, final int button, final boolean menu) throws Exception {
		final MouseEvent event = new MouseEvent(view, id, 0, 0, x, y, 1, menu, button);
		onEdt(() -> {
			if (id == MouseEvent.MOUSE_PRESSED) {
				view.getMouseListeners()[0].mousePressed(event);
			}
			else {
				view.getMouseMotionListeners()[0].mouseDragged(event);
			}
		});
	}

	@Test
	void onlyDraggingDataSelectsIt() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		onEdt(() -> view.setCurrentOffset(4));

		// The middle button
		mouse(MouseEvent.MOUSE_PRESSED, hexX(2), 12, MouseEvent.BUTTON2, false);
		mouse(MouseEvent.MOUSE_DRAGGED, hexX(20), 30, MouseEvent.BUTTON2, false);
		assertEquals(0, view.getSelectedByteCount());

		// The offsets
		mouse(MouseEvent.MOUSE_PRESSED, 20, 12);
		for (final int y : new int[] { 30, -5, 1000 }) {
			mouse(MouseEvent.MOUSE_DRAGGED, hexX(20), y);
			assertEquals(0, view.getSelectedByteCount());
		}

		mouse(MouseEvent.MOUSE_PRESSED, hexX(2), 12);
		mouse(MouseEvent.MOUSE_DRAGGED, hexX(20), 12);
		assertEquals(9, view.getSelectedByteCount());
	}

	@Test
	void theLeftButtonOpensContextMenusIfTheSystemWantsIt() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		final List<Long> offsets = new ArrayList<Long>();
		onEdt(() -> view.setMenuCreator(offset -> {
			offsets.add(offset);
			return null;
		}));
		mouse(MouseEvent.MOUSE_PRESSED, hexX(4), 12, MouseEvent.BUTTON1, false);
		assertEquals(0, offsets.size());
		mouse(MouseEvent.MOUSE_PRESSED, hexX(4), 12, MouseEvent.BUTTON1, true);
		assertEquals(Arrays.asList(2L), offsets);

		// The selection is kept if it was clicked.
		onEdt(() -> view.setSelection(1, 4));
		mouse(MouseEvent.MOUSE_PRESSED, hexX(4), 12, MouseEvent.BUTTON1, true);
		assertEquals(4, view.getSelectedByteCount());
	}

	@Test
	void thePreferredSizeIsKnownBeforeTheFirstPaint() throws Exception {
		onEdt(() -> view = new JHexView());
		final Dimension size = view.getPreferredSize();
		assertTrue(size.height > 200);
		onEdt(() -> {
			view.setSize(size);
			view.doLayout();
			view.setData(new byte[64]);
		});
		onEdt(() -> { });
		paint();
		assertEquals(size, view.getPreferredSize());
		assertFalse(horizontalScrollBar().isEnabled());

		onEdt(() -> view.setFontSize(20));
		assertTrue(view.getPreferredSize().width > size.width);

		// The size set by the program is kept.
		onEdt(() -> {
			view.setPreferredSize(new Dimension(700, 400));
			view.setBytesPerRow(8);
		});
		paint();
		assertEquals(new Dimension(700, 400), view.getPreferredSize());
	}

	@Test
	void disabledTextIsVisibleOnAnyGrayBackground() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		final Color gray = new Color(Color.GRAY.getRGB());
		onEdt(() -> {
			view.setBackgroundColorOffsetView(gray);
			view.setBackgroundColorHexView(gray);
			view.setBackgroundColorAsciiView(gray);
			view.setEnabled(false);
		});
		final BufferedImage image = paint();
		for (final int x : new int[] { 10, hexX(0) - 2, asciiX(0) - 2 }) {
			final Set<Integer> colors = new HashSet<Integer>();
			for (final int pixel : pixels(image, x, charWidth())) {
				colors.add(pixel);
			}
			assertTrue(colors.size() > 1, "x " + x);
		}
	}

	@Test
	void listenersAreNotifiedIfTheOffsetsChange() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		final List<String> events = new ArrayList<String>();
		onEdt(() -> {
			view.addHexListener((offset, byteCount) -> {
				assertEquals(view.getFirstSelectedOffset(), offset);
				events.add(offset + "+" + byteCount);
			});
			view.setBytesPerColumn(4);
			assertEquals(new ArrayList<String>(), events);
			view.setFlipBytes(true);
			view.setBytesPerColumn(8);
			view.setBytesPerRow(6);
			view.setBaseAddress(0x1000);
			view.setBaseAddress(0x1000);
		});
		assertEquals(Arrays.asList("3+0", "7+0", "5+0", "4101+0"), events);

		// Setting data with a base address is a single change.
		events.clear();
		onEdt(() -> view.setData(new byte[64], 0x2000));
		assertEquals(Arrays.asList("8197+0"), events);
	}

	@Test
	void listenersCanGoToAnOffsetWhenDataIsSet() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		final boolean[] done = new boolean[1];
		onEdt(() -> {
			view.addHexListener((offset, byteCount) -> {
				if (!done[0]) {
					done[0] = true;
					view.gotoOffset(5000);
				}
			});
			view.setData(new byte[10000]);
		});
		assertEquals(5000, view.getCurrentOffset());
		assertTrue(view.getFirstVisibleOffset() <= 5000 && 5000 < view.getFirstVisibleOffset() + view.getVisibleBytes());
	}

	@Test
	void aViewWithoutDataHasNoVisibleBytes() throws Exception {
		open(null, 0x1000, 300);
		assertEquals(0, view.getVisibleBytes());
		assertEquals(0x1000, view.getLastOffset());
	}

	@Test
	void theNumberOfVisibleBytesIsNeverNegative() throws Exception {
		for (int height = 0; height < 60; height += 5) {
			open(new Provider(new byte[100]), 0, 300);
			final int newHeight = height;
			onEdt(() -> {
				view.setSize(800, newHeight);
				view.doLayout();
			});
			onEdt(() -> { });
			onEdt(() -> verticalScrollBar().setValue(1000));
			assertTrue(view.getVisibleBytes() >= 0, "height " + height);
			onEdt(view::dispose);
		}
	}

	@Test
	void lowViewsCanBeScrolledToTheEnd() throws Exception {
		for (int height = 5; height < 80; height += 5) {
			open(new SimpleDataProvider(new byte[100]), 0, height);
			wheel(50);
			paint();
			onEdt(view::dispose);
		}
	}

	@Test
	void theKeyboardWorksWhileDataIsMissing() throws Exception {
		open(new PartialProvider(), 0, 300);
		onEdt(() -> view.gotoOffset(8000));
		paint();
		assertEquals(DefinitionStatus.UNDEFINED, view.getDefinitionStatus());
		waitForCheck(); // The provider gives up.
		onEdt(() -> assertTrue(SwingUtilities.processKeyBindings(
				new KeyEvent(view, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_PAGE_UP, KeyEvent.CHAR_UNDEFINED))));
		assertTrue(view.getCurrentOffset() < 8000);
		assertTrue(view.getFirstVisibleOffset() < 8000);
		press("PAGE_UP");
		paint();
		assertEquals(DefinitionStatus.DEFINED, view.getDefinitionStatus());
	}

	@Test
	void missingDataIsDrawnLikeADisabledView() throws Exception {
		open(new PartialProvider(), 0, 300);
		onEdt(() -> {
			view.setFontColorHexView1(Color.RED);
			view.setFontColorHexView2(Color.RED);
			view.gotoOffset(8000);
		});
		paint();
		final int[] waiting = pixels(paint(), hexX(0) - 5, 200);
		onEdt(() -> {
			view.setDefinitionStatus(DefinitionStatus.UNDEFINED);
			view.setEnabled(false);
		});
		assertArrayEquals(pixels(paint(), hexX(0) - 5, 200), waiting);
	}

	@Test
	void theNewestColorsAreShown() throws Exception {
		open(new Provider(new byte[16]), 0, 100);
		onEdt(() -> {
			view.colorize(0, 16, null, Color.PINK);
			view.colorize(4, 2, null, Color.CYAN);
		});
		BufferedImage image = paint();
		assertTrue(count(image, Color.CYAN) > 0);
		assertTrue(count(image, Color.PINK) > count(image, Color.CYAN));

		onEdt(() -> view.colorize(0, 16, null, Color.ORANGE));
		image = paint();
		assertTrue(count(image, Color.ORANGE) > 0);
		assertEquals(0, count(image, Color.CYAN) + count(image, Color.PINK));
	}

	@Test
	void draggingInTheHexViewReachesTheEndOfTheData() throws Exception {
		open(new Provider(new byte[100]), 0, 300);
		mouse(MouseEvent.MOUSE_PRESSED, hexX(4), 12);
		mouse(MouseEvent.MOUSE_DRAGGED, hexX(8), 12);
		assertEquals(4, view.getSelectionLength());
		mouse(MouseEvent.MOUSE_DRAGGED, hexX(8), 200); // Below the data
		assertEquals(98, view.getSelectedByteCount());
		mouse(MouseEvent.MOUSE_DRAGGED, asciiX(3), 12); // Beside the first row
		assertEquals(14, view.getSelectedByteCount());
		mouse(MouseEvent.MOUSE_DRAGGED, 5, 12);
		assertEquals(0, view.getFirstSelectedOffset());
		assertEquals(2, view.getSelectedByteCount());
		mouse(MouseEvent.MOUSE_DRAGGED, hexX(4), 12);
		assertEquals(0, view.getSelectedByteCount());

		for (int i = 0; i < 10; i++) {
			mouse(MouseEvent.MOUSE_DRAGGED, hexX(8), 1000); // Below the window
		}
		assertEquals(98, view.getSelectedByteCount());
		assertEquals(2, view.getFirstSelectedOffset());
	}

	@Test
	void theCaretStaysVisibleInNarrowViews() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		resize(200);
		final int right = 200 - verticalScrollBar().getWidth();
		for (final String key : new String[] { "RIGHT", "TAB", "LEFT", "TAB", "LEFT" }) {
			for (int i = 0; i < (key.equals("TAB") ? 1 : 31); i++) {
				press(key);
				final int scrolled = (Integer) field(view, "m_firstColumn") * charWidth();
				final int position = 2 * (int) view.getCurrentOffset();
				final boolean ascii = field(view, "m_activeView").toString().equals("ASCII_VIEW");
				final int x = (ascii ? asciiX(position / 2) : hexX(position)) - 2 - scrolled;
				assertTrue(x >= -charWidth() && x < right, key + " " + i + ": " + x);
			}
		}

		onEdt(() -> view.setCurrentOffset(0));
		onEdt(() -> view.gotoOffset(15));
		assertTrue(horizontalScrollBar().getValue() > 0);
		onEdt(() -> horizontalScrollBar().setValue(0));
		onEdt(() -> view.gotoOffset(15)); // The caret is already there.
		assertTrue(horizontalScrollBar().getValue() > 0);
	}

	@Test
	void clicksBesideTheKnobScrollAPage() throws Exception {
		open(new Provider(new byte[16000]), 0, 300);
		final int rows = view.getVisibleBytes() / 16;
		assertEquals(rows - 1, verticalScrollBar().getBlockIncrement(1));
		resize(200);
		assertTrue(horizontalScrollBar().getBlockIncrement(1) > 5);

		// More than one row per step
		open(new Provider(1L << 40), 0, 300);
		assertEquals(1, verticalScrollBar().getBlockIncrement(1));
	}

	@Test
	void clicksBesideTheTextDoNotMoveTheCaret() throws Exception {
		open(new Provider(new byte[100]), 0, 300);
		onEdt(() -> view.setSelection(10, 20));
		mouse(MouseEvent.MOUSE_PRESSED, 20, 12);
		assertEquals(0, view.getSelectedByteCount());
		assertEquals(30, view.getCurrentOffset());
	}

	@Test
	void largeOffsetsDoNotCoverTheData() throws Exception {
		open(null, 0, 300);
		onEdt(() -> {
			view.setAddressMode(JHexView.AddressMode.BIT32);
			view.setBaseAddress(0x89ABCDE0L);
		});
		final BufferedImage expected = paint();
		onEdt(() -> view.setBaseAddress(0x7123456789ABCDE0L));
		assertArrayEquals(pixels(expected, 0, 780), pixels(paint(), 0, 780));
	}

	@Test
	void listenersAreNotifiedIfTheLastFlippedColumnGrows() throws Exception {
		final byte[][] bytes = { new byte[2] };
		final class Growing extends AbstractDataProvider {
			@Override
			public byte[] getData(final long offset, final int length) {
				return new byte[length];
			}

			@Override
			public long getDataLength() {
				return bytes[0].length;
			}
		}
		final Growing provider = new Growing();
		open(provider, 0, 300);
		final List<Long> offsets = new ArrayList<Long>();
		onEdt(() -> {
			view.setBytesPerColumn(4);
			view.setFlipBytes(true);
			view.addHexListener((offset, byteCount) -> offsets.add(offset));
			provider.notifyDataChanged();
			bytes[0] = new byte[4];
			provider.notifyDataChanged();
		});
		assertEquals(3, view.getCurrentOffset());
		assertEquals(Arrays.asList(3L), offsets);
	}

	private String caret() {
		return view.getCurrentOffset() + (view.isAsciiViewActive() ? " ascii" : " hex")
				+ (view.isCaretAtSecondDigit() ? " second" : "");
	}

	@Test
	void programsCanFindOutWhereTheCaretIs() throws Exception {
		open(new Provider(new byte[20]), 0, 300);
		final List<String> events = new ArrayList<String>();
		onEdt(() -> view.addHexListener((offset, byteCount) -> events.add(caret())));
		assertEquals("0 hex", caret());
		press("RIGHT");
		press("RIGHT");
		type('A');
		type('B');
		press("RIGHT");
		press("TAB");
		press("RIGHT");
		type('x');
		press("TAB");
		assertEquals(Arrays.asList("0 hex second", "1 hex", "1 hex second", "2 hex", "2 hex second", "2 ascii", "3 ascii",
				"4 ascii", "4 hex"), events);

		mouse(MouseEvent.MOUSE_PRESSED, hexX(7), 12);
		assertEquals("3 hex second", caret());
		mouse(MouseEvent.MOUSE_PRESSED, asciiX(5), 12);
		assertEquals("5 ascii", caret());
		mouse(MouseEvent.MOUSE_PRESSED, 20, 12); // Not on any data
		assertEquals("5 ascii", caret());
		mouse(MouseEvent.MOUSE_PRESSED, hexX(10), 12);
		assertEquals("5 hex", caret());

		// Behind the last byte
		onEdt(() -> view.setCurrentOffset(20));
		assertEquals("20 hex", caret());
		press("LEFT");
		assertEquals("19 hex second", caret());

		// The second digit of a flipped byte is still its second digit.
		onEdt(() -> view.setFlipBytes(true));
		assertEquals("18 hex second", caret());

		// Without data
		onEdt(view::clearData);
		assertEquals("0 hex", caret());
	}

	/** Data that can grow and shrink. It does not report changes made by the view. */
	private static class ResizableProvider implements IDataProvider {
		byte[] bytes;
		final List<String> calls = new ArrayList<String>();

		ResizableProvider(final int... values) {
			bytes = new byte[values.length];
			for (int i = 0; i < values.length; i++) {
				bytes[i] = (byte) values[i];
			}
		}

		@Override
		public void deleteData(final long offset, final long count) {
			calls.add("delete " + offset + "+" + count);
			final byte[] old = bytes;
			bytes = Arrays.copyOf(old, (int) (old.length - count));
			System.arraycopy(old, (int) (offset + count), bytes, (int) offset, (int) (old.length - offset - count));
		}

		@Override
		public byte[] getData(final long offset, final int length) {
			return Arrays.copyOfRange(bytes, (int) offset, (int) offset + length);
		}

		@Override
		public long getDataLength() {
			return bytes.length;
		}

		@Override
		public void insertData(final long offset, final byte[] data) {
			calls.add("insert " + offset + "+" + data.length);
			final byte[] old = bytes;
			bytes = Arrays.copyOf(old, old.length + data.length);
			System.arraycopy(data, 0, bytes, (int) offset, data.length);
			System.arraycopy(old, (int) offset, bytes, (int) offset + data.length, (int) (old.length - offset));
		}

		@Override
		public boolean isEditable() {
			return true;
		}

		@Override
		public boolean isResizable() {
			return true;
		}

		@Override
		public void setData(final long offset, final byte[] data) {
			System.arraycopy(data, 0, bytes, (int) offset, data.length);
		}
	}

	private void typeAll(final String text) throws Exception {
		for (final char c : text.toCharArray()) {
			type(c);
		}
	}

	private static void assertBytes(final ResizableProvider provider, final int... values) {
		assertArrayEquals(new ResizableProvider(values).bytes, provider.bytes, Arrays.toString(provider.bytes));
	}

	@Test
	void bytesCanBeInsertedInTheHexView() throws Exception {
		final ResizableProvider provider = new ResizableProvider(1, 2);
		open(provider, 0x1000, 300);
		onEdt(() -> {
			view.setInsertMode(true);
			view.setCurrentOffset(0x1001);
		});
		type('A');
		assertBytes(provider, 1, 0xA0, 2);
		assertEquals("4097 hex second", caret());
		typeAll("Bcd");
		assertBytes(provider, 1, 0xAB, 0xCD, 2);
		assertEquals("4099 hex", caret());

		// At the end
		onEdt(() -> view.setCurrentOffset(0x1004));
		typeAll("123");
		assertBytes(provider, 1, 0xAB, 0xCD, 2, 0x12, 0x30);
		assertEquals("4101 hex second", caret());

		// Other keys change nothing.
		typeAll("g ");
		assertEquals(6, provider.bytes.length);
	}

	@Test
	void bytesCanBeInsertedInTheAsciiView() throws Exception {
		final ResizableProvider provider = new ResizableProvider('a', 'd');
		open(provider, 0x1000, 300);
		press("TAB");
		onEdt(() -> {
			view.setInsertMode(true);
			view.setCurrentOffset(0x1001);
		});
		typeAll("bc");
		assertBytes(provider, 'a', 'b', 'c', 'd');
		assertEquals("4099 ascii", caret());
		onEdt(() -> view.setCurrentOffset(0x1004));
		type('e');
		assertBytes(provider, 'a', 'b', 'c', 'd', 'e');
		assertEquals("4101 ascii", caret());
	}

	@Test
	void emptyDataCanBeFilledAndEmptiedAgain() throws Exception {
		final ResizableProvider provider = new ResizableProvider();
		open(provider, 0, 150);
		onEdt(() -> view.setInsertMode(true));
		for (int i = 0; i < 16 * 20; i++) {
			typeAll("5A");
		}
		assertEquals(16 * 20, provider.bytes.length);
		assertEquals(16 * 20, view.getCurrentOffset());
		assertTrue(view.getFirstVisibleOffset() > 0); // The new rows can be scrolled.
		paint();
		for (int i = 0; i < 16 * 20 + 1; i++) {
			press("BACK_SPACE");
		}
		assertEquals(0, provider.bytes.length);
		assertEquals("0 hex", caret());
		assertEquals(0, view.getFirstVisibleOffset());
		press("DELETE");
		paint();
	}

	@Test
	void singleBytesCanBeDeleted() throws Exception {
		final ResizableProvider provider = new ResizableProvider(1, 2, 3, 4, 5);
		open(provider, 0, 300);
		onEdt(() -> {
			view.setInsertMode(true);
			view.setCurrentOffset(2);
		});
		press("DELETE");
		assertBytes(provider, 1, 2, 4, 5);
		assertEquals("2 hex", caret());
		press("BACK_SPACE");
		assertBytes(provider, 1, 4, 5);
		assertEquals("1 hex", caret());

		// Backspace removes the byte that is being typed.
		type('9');
		press("BACK_SPACE");
		assertBytes(provider, 1, 4, 5);
		assertEquals("1 hex", caret());

		press("BACK_SPACE");
		press("BACK_SPACE"); // Nothing is before the first byte.
		assertBytes(provider, 4, 5);
		onEdt(() -> view.setCurrentOffset(2));
		press("DELETE"); // Nothing is behind the last byte.
		assertBytes(provider, 4, 5);
	}

	@Test
	void typingAndDeletingReplaceTheSelection() throws Exception {
		final ResizableProvider provider = new ResizableProvider(1, 2, 3, 4, 5, 6, 7);
		open(provider, 0, 300);
		onEdt(() -> {
			view.setInsertMode(true);
			view.setSelection(1, 3);
		});
		final List<String> events = new ArrayList<String>();
		onEdt(() -> view.addHexListener((offset, byteCount) -> events.add(caret() + " +" + byteCount)));
		type('A');
		assertBytes(provider, 1, 0xA0, 5, 6, 7);
		assertEquals(Arrays.asList("delete 1+3", "insert 1+1"), provider.calls);
		assertEquals(Arrays.asList("1 hex second +0"), events);

		for (final String key : new String[] { "DELETE", "BACK_SPACE" }) {
			onEdt(() -> view.setSelection(1, 2));
			press(key);
			assertEquals("1 hex", caret());
		}
		assertBytes(provider, 1);

		press("TAB");
		onEdt(() -> view.setSelection(0, 1));
		typeAll("xy");
		assertBytes(provider, 'x', 'y');
	}

	@Test
	void flippedBytesAreInsertedInTheOrderOfTheData() throws Exception {
		final ResizableProvider provider = new ResizableProvider(1, 2, 3, 4, 5, 6);
		open(provider, 0, 300);
		onEdt(() -> {
			view.setBytesPerColumn(4);
			view.setFlipBytes(true);
			view.setInsertMode(true);
			view.setCurrentOffset(1);
		});
		typeAll("AABBCC");
		assertBytes(provider, 1, 0xAA, 0xBB, 0xCC, 2, 3, 4, 5, 6);
		assertEquals("4 hex", caret());
		press("BACK_SPACE");
		assertBytes(provider, 1, 0xAA, 0xBB, 2, 3, 4, 5, 6);
		assertEquals("3 hex", caret());
		press("DELETE");
		assertBytes(provider, 1, 0xAA, 0xBB, 3, 4, 5, 6);
	}

	@Test
	void flippedSelectionsAreDeletedExactly() throws Exception {
		for (int first = 0; first < 23; first++) {
			for (int last = first; last < 23; last++) {
				final ResizableProvider provider = new ResizableProvider();
				provider.bytes = numbers(23);
				final int start = 2 * first;
				final int length = 2 * (last - first + 1);
				open(null, 0, 300);
				final byte[][] selected = new byte[1][];
				onEdt(() -> {
					view.setData(provider);
					view.setBytesPerColumn(4);
					view.setBytesPerRow(10);
					view.setFlipBytes(true);
					view.setInsertMode(true);
				});
				onEdt(() -> view.setCurrentOffset(0)); // The last digit in the first column
				for (int i = 0; i < 6; i++) {
					press("LEFT");
				}
				for (int i = 0; i < start; i++) {
					press("RIGHT");
				}
				onEdt(() -> {
					view.setSelectionLength(length);
					selected[0] = view.getSelectedBytes();
				});
				assertEquals(length / 2, selected[0].length);
				press("DELETE");
				final Set<Byte> rest = new HashSet<Byte>();
				for (final byte value : provider.bytes) {
					rest.add(value);
				}
				assertEquals(23 - selected[0].length, rest.size());
				for (final byte value : selected[0]) {
					assertFalse(rest.contains(value));
				}
				assertTrue(provider.calls.size() <= 3, provider.calls.toString());
				onEdt(view::dispose);
			}
		}
	}

	@Test
	void nothingIsInsertedUnlessTheProgramAndTheProviderSupportIt() throws Exception {
		// The insert mode is off.
		final ResizableProvider provider = new ResizableProvider(1, 2);
		open(provider, 0, 300);
		assertFalse(view.isInsertMode());
		typeAll("AB");
		press("DELETE");
		press("BACK_SPACE");
		assertBytes(provider, 0xAB, 2);
		assertFalse(view.getActionMap().get("DELETE").isEnabled()); // The program can use the key.
		onEdt(() -> view.setInsertMode(true));
		assertTrue(view.isInsertMode());
		assertTrue(view.getActionMap().get("DELETE").isEnabled());

		// The data is undefined or the view is disabled.
		onEdt(() -> view.setDefinitionStatus(DefinitionStatus.UNDEFINED));
		type('1');
		press("DELETE");
		onEdt(() -> {
			view.setDefinitionStatus(DefinitionStatus.DEFINED);
			view.setEnabled(false);
		});
		type('1');
		press("DELETE");
		assertBytes(provider, 0xAB, 2);

		// The provider can only overwrite.
		final byte[] bytes = { 1, 2 };
		onEdt(() -> {
			view.setEnabled(true);
			view.setData(bytes);
		});
		typeAll("CD");
		press("DELETE");
		assertArrayEquals(new byte[] { (byte) 0xCD, 2 }, bytes);
	}

	@Test
	void missingDataIsNotMoved() throws Exception {
		final ResizableProvider provider = new ResizableProvider(new int[2000]) {
			@Override
			public boolean hasData(final long offset, final int length) {
				return offset + length <= 1000;
			}
		};
		open(provider, 0, 300);
		onEdt(() -> view.setInsertMode(true));
		for (final int offset : new int[] { 1500, 2000 }) {
			for (int i = 0; i < 3; i++) {
				onEdt(() -> {
					view.setDefinitionStatus(DefinitionStatus.DEFINED);
					view.setCurrentOffset(offset);
				});
				if (i == 0) {
					type('A');
				}
				else {
					press(i == 1 ? "DELETE" : "BACK_SPACE");
				}
			}
		}
		assertEquals(new ArrayList<String>(), provider.calls);
	}

	@Test
	void allColorsCanBeChanged() throws Exception {
		open(new Provider(numbers(64)), 0, 300);
		onEdt(() -> view.setFontSize(30)); // Large characters have pixels that are not blended.
		assertEquals(0, count(paint(), Color.MAGENTA));

		onEdt(() -> view.setSeparatorColor(Color.MAGENTA));
		assertEquals(Color.MAGENTA, view.getSeparatorColor());
		assertTrue(count(paint(), Color.MAGENTA) >= 250);
		onEdt(() -> view.setSeparatorColor(Color.BLACK));

		onEdt(() -> view.setHighlightColor(Color.MAGENTA));
		assertEquals(Color.MAGENTA, view.getHighlightColor());
		assertEquals(0, count(paint(), Color.MAGENTA));
		final int x = 20 + 8 * charWidth() + 12;
		hover(x);
		assertTrue(count(paint(), Color.MAGENTA) > 0);
		onEdt(() -> view.setHighlightColor(new Color(0, true)));
		final BufferedImage transparent = paint();
		hover(5);
		assertArrayEquals(pixels(paint(), 0, 780), pixels(transparent, 0, 780));

		onEdt(() -> view.setSelection(0, 4));
		assertNull(view.getFontColorSelection());
		onEdt(() -> view.setFontColorSelection(Color.MAGENTA));
		assertEquals(Color.MAGENTA, view.getFontColorSelection());
		assertTrue(count(paint(), Color.MAGENTA) > 0);
		onEdt(() -> view.setFontColorSelection(null));
		assertEquals(0, count(paint(), Color.MAGENTA));

		onEdt(() -> {
			view.setFontColorDisabled(Color.MAGENTA);
			view.setEnabled(false);
		});
		assertEquals(Color.MAGENTA, view.getFontColorDisabled());
		assertTrue(count(paint(), Color.MAGENTA) > 0);
		onEdt(() -> view.setEnabled(true));

		// The caret is only drawn in a focused window.
		final BufferedImage image = new BufferedImage(800, 300, BufferedImage.TYPE_INT_RGB);
		final Method drawCaret = JHexView.class.getDeclaredMethod("drawCaret", Graphics.class);
		drawCaret.setAccessible(true);
		onEdt(() -> {
			view.setCaretColor(Color.MAGENTA);
			view.setCurrentOffset(1);
			((Caret) field(view, "m_caret")).setVisible(true);
			drawCaret.invoke(view, image.getGraphics());
		});
		assertEquals(Color.MAGENTA, view.getCaretColor());
		assertTrue(count(image, Color.MAGENTA) > 10);

		onEdt(() -> {
			assertEquals(Color.YELLOW, view.getSelectionColor());
			assertThrows(NullPointerException.class, () -> view.setCaretColor(null));
			assertThrows(NullPointerException.class, () -> view.setSeparatorColor(null));
			assertThrows(NullPointerException.class, () -> view.setHighlightColor(null));
			assertThrows(NullPointerException.class, () -> view.setFontColorDisabled(null));
		});
	}

	@Test
	void selectedBytesKeepTheirTextColor() throws Exception {
		for (final boolean ascii : new boolean[] { false, true }) {
			for (final boolean range : new boolean[] { false, true }) {
				open(new Provider(numbers(64)), 0, 300);
				onEdt(() -> {
					view.setFontSize(30);
					if (range) {
						view.colorize(0, 64, Color.MAGENTA, null);
					}
					else {
						view.setColormap((offset, value) -> ByteColors.text(Color.MAGENTA));
					}
				});
				if (ascii) {
					press("TAB");
				}
				onEdt(() -> view.setSelection(0, 64));
				BufferedImage image = paint();
				assertTrue(count(image, Color.MAGENTA) > 0);
				assertTrue(count(image, Color.YELLOW) > 0);

				// The program can choose another color for the selection.
				onEdt(() -> view.setFontColorSelection(Color.BLACK));
				image = paint();
				assertEquals(0, count(image, Color.MAGENTA));

				// Text that was chosen for another background is not used on the selection.
				onEdt(() -> {
					view.setFontColorSelection(null);
					view.colorize(0, 64, Color.MAGENTA, Color.CYAN);
				});
				image = paint();
				assertEquals(0, count(image, Color.MAGENTA) + count(image, Color.CYAN));
				onEdt(view::clearSelection);
				image = paint();
				assertTrue(count(image, Color.MAGENTA) > 0 && count(image, Color.CYAN) > 0);
				onEdt(view::dispose);
			}
		}
	}

	private void key(final int code, final int modifiers) throws Exception {
		onEdt(() -> assertTrue(SwingUtilities.processKeyBindings(
				new KeyEvent(view, KeyEvent.KEY_PRESSED, 0, modifiers, code, KeyEvent.CHAR_UNDEFINED))));
	}

	private void shiftClick(final int x, final int y) throws Exception {
		onEdt(() -> view.getMouseListeners()[0].mousePressed(new MouseEvent(view, MouseEvent.MOUSE_PRESSED, 0,
				InputEvent.SHIFT_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1)));
	}

	/** Returns the first selected offset, the number of bytes and the end that does not move. */
	private String selection() {
		return view.getFirstSelectedOffset() + "+" + view.getSelectedByteCount() + " from " + view.getSelectionAnchor();
	}

	@Test
	void homeAndEndMoveTheCaret() throws Exception {
		open(new Provider(new byte[16 * 100 + 5]), 0, 150);
		final int ctrl = InputEvent.CTRL_DOWN_MASK;
		for (int i = 0; i < 2; i++) {
			onEdt(() -> view.setCurrentOffset(20));
			key(KeyEvent.VK_END, 0);
			assertEquals(31, view.getCurrentOffset());
			key(KeyEvent.VK_END, 0);
			assertEquals(31, view.getCurrentOffset());
			key(KeyEvent.VK_HOME, 0);
			assertEquals(16, view.getCurrentOffset());
			key(KeyEvent.VK_HOME, 0);
			assertEquals(16, view.getCurrentOffset());
			key(KeyEvent.VK_END, ctrl);
			assertEquals(1605, view.getCurrentOffset());
			assertTrue(view.getFirstVisibleOffset() + view.getVisibleBytes() == 1605);
			key(KeyEvent.VK_HOME, 0);
			assertEquals(1600, view.getCurrentOffset());
			key(KeyEvent.VK_END, 0); // Bytes can be added behind the last one.
			assertEquals(1605, view.getCurrentOffset());
			key(KeyEvent.VK_HOME, ctrl);
			assertEquals(0, view.getCurrentOffset());
			assertEquals(0, view.getFirstVisibleOffset());
			assertEquals(0, view.getSelectedByteCount());
			press("TAB");
		}

		// Empty data and an empty last row
		for (final int size : new int[] { 0, 16 }) {
			onEdt(() -> {
				view.setData(new byte[size]);
				view.setCurrentOffset(size);
			});
			key(KeyEvent.VK_END, 0);
			key(KeyEvent.VK_HOME, 0);
			assertEquals(size, view.getCurrentOffset());
		}
		onEdt(view::clearData);
		key(KeyEvent.VK_END, ctrl);
		key(KeyEvent.VK_HOME, 0);
	}

	@Test
	void homeAndEndExtendTheSelection() throws Exception {
		open(new Provider(new byte[100]), 0, 300);
		final int shift = InputEvent.SHIFT_DOWN_MASK;
		final int ctrl = InputEvent.CTRL_DOWN_MASK;
		for (int i = 0; i < 2; i++) {
			onEdt(() -> view.setCurrentOffset(20));
			for (int k = 0; k < 2; k++) { // Pressing the key again does not select the next row.
				key(KeyEvent.VK_END, shift);
				assertEquals("20+12 from 20", selection());
			}
			key(KeyEvent.VK_HOME, shift);
			assertEquals("16+4 from 20", selection());
			key(KeyEvent.VK_END, shift | ctrl);
			assertEquals("20+80 from 20", selection());
			key(KeyEvent.VK_HOME, shift | ctrl);
			assertEquals("0+20 from 20", selection());

			// The next row is selected if the caret was moved there.
			onEdt(() -> view.setCurrentOffset(16));
			key(KeyEvent.VK_DOWN, shift);
			assertEquals("16+16 from 16", selection());
			key(KeyEvent.VK_END, shift);
			assertEquals("16+32 from 16", selection());
			key(KeyEvent.VK_END, 0);
			assertEquals("47+0 from 47", selection());
			press("TAB");
		}
	}

	@Test
	void selectingToTheEndOfTheRowDoesNotScroll() throws Exception {
		open(new Provider(new byte[1600]), 0, 150);
		final int last = view.getVisibleBytes() - 10;
		onEdt(() -> view.setCurrentOffset(last));
		key(KeyEvent.VK_END, InputEvent.SHIFT_DOWN_MASK);
		assertEquals(10, view.getSelectedByteCount());
		assertEquals(0, view.getFirstVisibleOffset());

		// Narrow views show the end of the row.
		resize(200);
		onEdt(() -> view.setCurrentOffset(4));
		key(KeyEvent.VK_END, InputEvent.SHIFT_DOWN_MASK);
		assertTrue(horizontalScrollBar().getValue() > 10);
	}

	@Test
	void shiftAndClickExtendTheSelection() throws Exception {
		open(new Provider(new byte[100]), 0, 300);
		mouse(MouseEvent.MOUSE_PRESSED, hexX(8), 12);
		shiftClick(hexX(16), 12);
		assertEquals("4+4 from 4", selection());
		shiftClick(hexX(4), 12);
		assertEquals("2+2 from 4", selection());
		mouse(MouseEvent.MOUSE_DRAGGED, hexX(12), 12);
		assertEquals("4+2 from 4", selection());

		// Other places change nothing.
		shiftClick(20, 12);
		assertEquals("4+2 from 4", selection());

		// Below the data
		shiftClick(hexX(3), 200);
		assertEquals("4+96 from 4", selection());

		// The selection continues in the other view.
		shiftClick(asciiX(9), 12);
		assertTrue(view.isAsciiViewActive());
		assertEquals("4+6 from 4", selection());
		shiftClick(asciiX(1), 12);
		assertEquals("1+3 from 4", selection());
		shiftClick(hexX(16), 12);
		assertFalse(view.isAsciiViewActive());
		assertEquals("4+4 from 4", selection());

		onEdt(view::clearData);
		shiftClick(hexX(16), 12);
		assertEquals("0+0 from 0", selection());
	}

	@Test
	void programsCanChooseBothEndsOfTheSelection() throws Exception {
		open(new Provider(numbers(100)), 0x1000, 300);
		for (final boolean flip : new boolean[] { false, true }) {
			onEdt(() -> {
				view.setBytesPerColumn(4);
				view.setFlipBytes(flip);
			});
			for (int anchor = 0; anchor <= 100; anchor += 3) {
				for (int caret = 0; caret <= 100; caret += 7) {
					final int first = Math.min(anchor, caret);
					final int last = Math.max(anchor, caret);
					final int from = anchor;
					final int to = caret;
					onEdt(() -> view.setSelectionEnds(0x1000 + from, 0x1000 + to));
					assertEquals(last - first, view.getSelectedByteCount());
					assertEquals(0x1000 + first, view.getFirstSelectedOffset());
					assertEquals(0x1000 + from, first == last ? 0x1000 + from : view.getSelectionAnchor());
					assertArrayEquals(Arrays.copyOfRange(numbers(100), first, last), view.getSelectedBytes());
					if (!flip) {
						assertEquals(0x1000 + to, view.getCurrentOffset());
					}
				}
			}
		}

		// The keyboard continues where the program stopped.
		onEdt(() -> {
			view.setFlipBytes(false);
			view.setSelectionEnds(0x1020, 0x1010);
		});
		key(KeyEvent.VK_UP, InputEvent.SHIFT_DOWN_MASK);
		assertEquals(0x1000, view.getFirstSelectedOffset());
		assertEquals(32, view.getSelectedByteCount());

		onEdt(() -> {
			for (final long invalid : new long[] { -1, 0, 0xFFF, 0x1065, Long.MAX_VALUE, Long.MIN_VALUE }) {
				assertThrows(IllegalArgumentException.class, () -> view.setSelectionEnds(invalid, 0x1000));
				assertThrows(IllegalArgumentException.class, () -> view.setSelectionEnds(0x1064, invalid));
				assertThrows(IllegalArgumentException.class, () -> view.setSelectionEnds(invalid, invalid));
			}
			assertEquals(0x1000, view.getFirstSelectedOffset());
			view.clearData();
			assertThrows(IllegalStateException.class, () -> view.setSelectionEnds(0x1000, 0x1000));
		});
	}

	@Test
	void theCaretChosenByTheProgramIsVisible() throws Exception {
		open(new Provider(new byte[1600]), 0, 150);
		onEdt(() -> view.setSelectionEnds(10, 800));
		assertTrue(view.getFirstVisibleOffset() <= 800 && 800 < view.getFirstVisibleOffset() + view.getVisibleBytes());
		onEdt(() -> view.setSelectionEnds(800, 10));
		assertEquals(0, view.getFirstVisibleOffset());
	}

	private void wheel(final int modifiers, final int type, final int amount, final int notches) throws Exception {
		onEdt(() -> view.getMouseWheelListeners()[0].mouseWheelMoved(new MouseWheelEvent(view, 0, 0, modifiers, 0, 0, 0,
				false, type, amount, notches)));
	}

	@Test
	void theWheelFollowsTheSettingsOfTheSystem() throws Exception {
		open(new Provider(new byte[1600]), 0, 300);
		wheel(0, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, 2);
		assertEquals(6 * 16, view.getFirstVisibleOffset());
		wheel(0, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, -1);
		assertEquals(3 * 16, view.getFirstVisibleOffset());
		wheel(0, MouseWheelEvent.WHEEL_BLOCK_SCROLL, 3, 1);
		assertEquals(3 * 16 + view.getVisibleBytes() - 16, view.getFirstVisibleOffset());
	}

	@Test
	void sidewaysSwipesScrollSideways() throws Exception {
		open(new Provider(new byte[1600]), 0, 300);
		wheel(InputEvent.SHIFT_DOWN_MASK, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, 1);
		assertEquals(0, horizontalScrollBar().getValue()); // Everything is visible.
		resize(200);
		wheel(InputEvent.SHIFT_DOWN_MASK, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, 2);
		assertEquals(6, horizontalScrollBar().getValue());
		wheel(InputEvent.SHIFT_DOWN_MASK, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, -1);
		assertEquals(3, horizontalScrollBar().getValue());
		wheel(InputEvent.SHIFT_DOWN_MASK, MouseWheelEvent.WHEEL_BLOCK_SCROLL, 3, 1);
		assertTrue(horizontalScrollBar().getValue() > 10);
		assertEquals(0, view.getFirstVisibleOffset());
	}

	@Test
	void theCaretStaysVisibleAfterMoving() throws Exception {
		open(new Provider(new byte[1600]), 0, 300);
		onEdt(view::addNotify);
		final Caret caret = (Caret) field(view, "m_caret");
		final Timer timer = (Timer) field(caret, "m_timer");
		final int[] hidden = new int[1];
		final long[] moved = { System.nanoTime() };
		for (int i = 0; i < 30; i++) {
			final int offset = i;
			onEdt(() -> {
				// Slow computers can need so long that the caret blinks.
				final boolean slow = System.nanoTime() - moved[0] > 400000000L;
				hidden[0] += caret.isVisible() || slow || offset == 0 ? 0 : 1;
				moved[0] = System.nanoTime();
				view.setCurrentOffset(offset);
				assertTrue(caret.isVisible());
			});
			Thread.sleep(40);
		}
		assertEquals(0, hidden[0]); // The caret does not blink while it is moving.
		assertTrue(timer.isRunning());

		// It blinks again afterwards.
		for (int i = 0; i < 100 && hidden[0] == 0; i++) {
			Thread.sleep(20);
			onEdt(() -> hidden[0] += caret.isVisible() ? 0 : 1);
		}
		assertTrue(hidden[0] > 0);
		onEdt(view::removeNotify);
		onEdt(() -> view.setCurrentOffset(0));
		assertFalse(timer.isRunning()); // A running timer would keep the program alive.
	}

	@Test
	void theHighlightFollowsTheMouseWhileDragging() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		hover(hexX(4));
		mouse(MouseEvent.MOUSE_PRESSED, hexX(4), 12);
		mouse(MouseEvent.MOUSE_DRAGGED, hexX(20), 12);
		paint();
		assertEquals(20L, field(view, "m_lastHighlightedNibble"));
	}

	@Test
	void theCaretStaysVisibleIfTheFontGrows() throws Exception {
		open(new Provider(new byte[1600]), 0, 300);
		final int offset = view.getVisibleBytes() - 1;
		onEdt(() -> {
			view.setCurrentOffset(offset);
			view.setFontSize(30);
		});
		assertTrue(offset < view.getFirstVisibleOffset() + view.getVisibleBytes());

		// The view does not jump to a caret that was not visible before.
		onEdt(() -> {
			view.setCurrentOffset(1500);
			verticalScrollBar().setValue(0);
			view.setFontSize(12);
		});
		assertEquals(0, view.getFirstVisibleOffset());
	}

	@Test
	void theArrowsOfTheNumberPadMoveTheCaret() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		key(KeyEvent.VK_KP_DOWN, 0);
		key(KeyEvent.VK_KP_RIGHT, 0);
		assertEquals("16 hex second", caret());
		key(KeyEvent.VK_KP_LEFT, 0);
		key(KeyEvent.VK_KP_UP, 0);
		assertEquals("0 hex", caret());
		key(KeyEvent.VK_KP_DOWN, InputEvent.SHIFT_DOWN_MASK);
		assertEquals("0+16 from 0", selection());
	}

	@Test
	void theFontCanBeChanged() throws Exception {
		open(new Provider(numbers(64)), 0, 300);
		final int[] before = pixels(paint(), 0, 780);
		final int width = view.getHexViewWidth();
		final Font font = view.getFont();

		onEdt(() -> view.setFont(font.deriveFont(Font.BOLD, 20f)));
		assertFalse(Arrays.equals(before, pixels(paint(), 0, 780)));
		assertEquals(20, view.getFontSize());
		assertTrue(view.getHexViewWidth() > width);

		// The size changes nothing but the size.
		onEdt(() -> view.setFontSize(30));
		assertEquals(font.deriveFont(Font.BOLD, 30f), view.getFont());

		onEdt(() -> view.setFont(font));
		assertArrayEquals(before, pixels(paint(), 0, 780));
		onEdt(() -> assertThrows(NullPointerException.class, () -> view.setFont(null)));
	}

	@Test
	void wideCharactersFitIntoTheirCells() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		onEdt(() -> view.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 20)));
		final FontMetrics metrics = view.getFontMetrics(view.getFont());
		assertTrue((Integer) field(view, "m_charWidth") >= metrics.charWidth('W') - 1);
	}

	@Test
	void bothViewsShowTheSelectionOfUndefinedData() throws Exception {
		open(new Provider(new byte[64]), 0, 300);
		onEdt(() -> {
			view.setSelection(0, 8);
			view.colorize(16, 8, null, Color.CYAN);
			view.setDefinitionStatus(DefinitionStatus.UNDEFINED);
		});
		final BufferedImage image = paint();
		final int asciiLeft = asciiX(0) - 5;
		for (final Color color : new Color[] { Color.YELLOW, Color.CYAN }) {
			assertTrue(count(image.getSubimage(0, 0, asciiLeft, 280), color) > 0);
			assertTrue(count(image.getSubimage(asciiLeft, 0, 780 - asciiLeft, 280), color) > 0);
		}
	}

	@Test
	void theCaretIsVisibleAfterEveryJump() throws Exception {
		open(new Provider(new byte[1600]), 0, 300);
		final Caret caret = (Caret) field(view, "m_caret");
		final Runnable[] jumps = {
			() -> view.setCurrentOffset(700),
			() -> view.setCurrentOffset(700),
			() -> view.setSelection(100, 5),
			() -> view.setSelection(100, 5),
			() -> view.setSelectionEnds(800, 20),
			() -> view.setSelectionEnds(800, 20),
			() -> view.gotoOffset(900),
			() -> view.gotoOffset(900),
		};
		for (int i = 0; i < jumps.length; i++) {
			final int jump = i;
			onEdt(() -> {
				caret.setVisible(false);
				jumps[jump].run();
				assertTrue(caret.isVisible(), "Jump " + jump);
			});
		}
	}
}
