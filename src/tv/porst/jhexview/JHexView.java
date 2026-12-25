package tv.porst.jhexview;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.AdjustmentEvent;
import java.awt.event.AdjustmentListener;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JPopupMenu;
import javax.swing.JScrollBar;
import javax.swing.KeyStroke;
import javax.swing.Timer;


/**
 * The JHexView component is a Java component that can be used to display
 * data in hexadecimal format.
 *
 * @author sp
 *
 */
public final class JHexView extends JComponent {

	private static final long serialVersionUID = -2402458562501988128L;

	/**
	 * Two characters are needed to display a byte in the hex window.
	 */
	private static final int CHARACTERS_PER_BYTE = 2;

	/**
	 * Lookup table to convert byte values into printable strings.
	 */
	private static final String[] HEX_BYTES =
	{ "00", "01", "02", "03", "04", "05", "06", "07", "08", "09", "0A", "0B", "0C", "0D", "0E", "0F", "10", "11", "12", "13", "14", "15", "16", "17", "18", "19", "1A", "1B", "1C", "1D", "1E", "1F", "20", "21", "22", "23", "24", "25", "26", "27", "28", "29", "2A", "2B", "2C", "2D", "2E", "2F", "30", "31", "32", "33", "34", "35", "36", "37", "38", "39", "3A", "3B", "3C", "3D", "3E", "3F", "40", "41", "42", "43", "44", "45", "46", "47", "48", "49", "4A", "4B", "4C", "4D", "4E", "4F", "50", "51", "52", "53", "54", "55", "56", "57", "58", "59", "5A", "5B", "5C", "5D", "5E", "5F", "60", "61", "62", "63", "64", "65", "66", "67", "68", "69", "6A", "6B", "6C", "6D", "6E", "6F", "70", "71", "72", "73", "74", "75", "76", "77", "78", "79", "7A", "7B", "7C", "7D", "7E", "7F", "80", "81", "82", "83", "84", "85", "86", "87", "88", "89", "8A", "8B", "8C", "8D", "8E", "8F", "90", "91", "92", "93", "94", "95", "96", "97", "98", "99", "9A", "9B", "9C", "9D", "9E", "9F", "A0", "A1", "A2", "A3", "A4", "A5", "A6", "A7", "A8", "A9", "AA", "AB", "AC", "AD", "AE", "AF", "B0", "B1", "B2", "B3", "B4", "B5", "B6", "B7", "B8", "B9", "BA", "BB", "BC", "BD", "BE", "BF", "C0", "C1", "C2", "C3", "C4", "C5", "C6", "C7", "C8", "C9", "CA", "CB", "CC", "CD", "CE", "CF", "D0", "D1", "D2", "D3", "D4", "D5", "D6", "D7", "D8", "D9", "DA", "DB", "DC", "DD", "DE", "DF", "E0", "E1", "E2", "E3", "E4", "E5", "E6", "E7", "E8", "E9", "EA", "EB", "EC", "ED", "EE", "EF", "F0", "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9", "FA", "FB", "FC", "FD", "FE", "FF", };

	private static final int PADDING_OFFSETVIEW = 20;

	private static final int NIBBLES_PER_BYTE = 2;

	/**
	 * Number of rows that fit into the preferred size.
	 */
	private static final int PREFERRED_ROWS = 20;

	/**
	 * Number of offsets that fit into 8 digits.
	 */
	private static final long MAX_SIZE_32BIT = 1L << 32;

	/**
	 * Maximum number of steps of the vertical scroll bar.
	 */
	private static final int MAX_SCROLL_STEPS = 1 << 30;

	private static final boolean IS_MAC = System.getProperty("os.name").startsWith("Mac");

	/**
	 * List of listeners that are notified if something happens in the
	 * hex panel component.
	 */
	// Listeners can be added or removed while they are notified.
	private final List<IHexViewListener> m_listeners = new CopyOnWriteArrayList<IHexViewListener>();

	/**
	 * The data set that is displayed in the component.
	 */
	private IDataProvider m_dataProvider;

	/**
	 * Number of bytes shown per row.
	 */
	private int m_bytesPerRow = 16;

	/**
	 * Font used to draw the data.
	 */
	private Font m_font = new Font(getMonospaceFont(), 0, 12);

	/**
	 * Currently selected position. Note that this field
	 * is twice as large as the length of data because nibbles
	 * can be selected.
	 */
	private long m_selectionStart = 0;

	/**
	 * Current selection length in nibbles. This value can be negative
	 * if nibbles before the current position are selected.
	 */
	private long m_selectionLength = 0;

	/**
	 * Determines the window where the caret is shown.
	 */
	private Views m_activeView = Views.HEX_VIEW;

	/**
	 * Width of the hex view in pixels.
	 */
	private int m_hexViewWidth = 270;

	/**
	 * Width of the space between columns in pixels.
	 */
	private int m_columnSpacing = 4;

	/**
	 * Number of bytes per column.
	 */
	private int m_bytesPerColumn = 2;

	/**
	 * Background color of the offset view.
	 */
	private Color m_bgColorOffset = Color.GRAY;

	/**
	 * Background color of the hex view.
	 */
	private Color m_bgColorHex = Color.WHITE;

	/**
	 * Background color of the ASCII view.
	 */
	private Color m_bgColorAscii = Color.WHITE;

	/**
	 * Font color of the offset view.
	 */
	private Color m_fontColorOffsets = Color.WHITE;

	/**
	 * Font color of the hex view.
	 */
	private Color m_fontColorHex1 = Color.BLUE;

	/**
	 * Font color of the hex view.
	 */
	private Color m_fontColorHex2 = new Color(0x3399FF);

	/**
	 * Font color of the ASCII view.
	 */
	private Color m_fontColorAscii = new Color(0x339900);

	/**
	 * Used to store the height of a single row.
	 * This value is updated every time the component is drawn.
	 */
	private int m_rowHeight = 12;

	/**
	 * Used to store the width of a single character.
	 * This value is updated every time the component is drawn.
	 */
	private int m_charWidth = 8;

	/**
	 * Scrollbar that is used to scroll through the dataset.
	 */
	private final JScrollBar m_scrollbar = new JScrollBar(JScrollBar.VERTICAL, 0, 1, 0, 1);;

	/**
	 * Horizontal scrollbar that is used to scroll through the dataset.
	 */
	private final JScrollBar m_horizontalScrollbar = new JScrollBar(JScrollBar.HORIZONTAL, 0, 1, 0, 1);;

	/**
	 * The first visible row.
	 */
	private long m_firstRow = 0;

	/**
	 * The last row that can be scrolled to the top.
	 */
	private long m_lastFirstRow = 0;

	/**
	 * Number of rows per step of the vertical scroll bar. It is only larger
	 * than 1 if there are more rows than the scroll bar can handle.
	 */
	private long m_rowsPerScrollStep = 1;

	/**
	 * The first visible column.
	 */
	private int m_firstColumn = 0;

	/**
	 * Address of the first offset in the data set.
	 */
	private long m_baseAddress = 0;

	/**
	 * Last x-coordinate of the mouse cursor in the component.
	 */
	private int m_lastMouseX = 0;

	/**
	 * Last y-coordinate of the mouse cursor in the component.
	 */
	private int m_lastMouseY = 0;

	/**
	 * Flag that determines whether the component reacts to user
	 * input or not.
	 */
	private boolean m_enabled = true;

	/**
	 * Color that is used to draw all text in disabled components.
	 */
	private Color m_disabledColor = Color.GRAY;

	/**
	 * Blinking caret of the component. It only blinks while the component is part
	 * of a window.
	 */
	private final Caret m_caret = new Caret(this::repaint);

	/**
	 * Left-padding of the hex view in pixels.
	 */
	private final int m_paddingHexLeft = 10;

	/**
	 * Left-padding of the ASCII view in pixels.
	 */
	private final int m_paddingAsciiLeft = 10;

	/**
	 * Position of the first line of text in all views in pixels. It depends on
	 * the size of the font.
	 */
	private int m_paddingTop = 16;

	/**
	 * Height of a drawn character in the component.
	 */
	private int m_charHeight = 8;

	/**
	 * Color that is used to highlight data when the
	 * mouse cursor hovers of the data.
	 */
	private Color m_colorHighlight = Color.LIGHT_GRAY;

	/**
	 * Color of the caret.
	 */
	private Color m_caretColor = Color.RED;

	/**
	 * Color of the lines between the views.
	 */
	private Color m_separatorColor = Color.BLACK;

	/**
	 * Text color of selected bytes or null to use their normal color.
	 */
	private Color m_fontColorSelection = null;

	/**
	 * Start with an undefined definition status.
	 */
	private DefinitionStatus m_status = DefinitionStatus.DEFINED;

	/**
	 * The menu creator is used to create popup menus when
	 * the user right-clicks on the hex view control.
	 */
	private IMenuCreator m_menuCreator;

	/**
	 * Current addressing mode (automatic, 32bit or 64bit)
	 */
	private AddressMode m_addressMode = AddressMode.AUTO;

	/**
	 * Width of the offset view part of the component.
	 */
	private int m_offsetViewWidth;

	/**
	 * Manager that keeps track of specially colored byte ranges.
	 */
	private final ColoredRangeManager[] m_coloredRanges = new ColoredRangeManager[10];

	/**
	 * Used to measure characters. Text is always measured at the standard
	 * resolution so that the layout does not depend on the screen scaling.
	 */
	private final Graphics m_measureGraphics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).getGraphics();

	/**
	 * Timer that is used to refresh the component if no data for the selected
	 * range is available.
	 */
	private Timer m_updateTimer;

	/**
	 * Determines whether the selection was extended to the end of a row with the
	 * keyboard. The caret is at the start of the next row then.
	 */
	private boolean m_caretAtRowEnd = false;

	/**
	 * Size of the data when the listeners were notified the last time.
	 */
	private long m_notifiedDataLength = 0;

	/**
	 * Flag that indicates whether the component is undefined only because the
	 * data provider did not have the data yet.
	 */
	private boolean m_waitingForData = false;

	/**
	 * Default internal listener that is used to handle various events.
	 */
	private final InternalListener m_listener = new InternalListener();

	/**
	 * Action that's executed when the user presses the left arrow key.
	 */
	private final LeftAction m_leftAction = new LeftAction();

	/**
	 * Action that's executed when the user presses the right arrow key.
	 */
	private final RightAction m_rightAction = new RightAction();

	/**
	 * Action that's executed when the user presses the up arrow key.
	 */
	private final UpAction m_upAction = new UpAction();

	/**
	 * Action that's executed when the user presses the down arrow key.
	 */
	private final DownAction m_downAction = new DownAction();

	/**
	 * Action that's executed when the user presses the page up key.
	 */
	private final PageUpAction m_pageUpAction = new PageUpAction();

	/**
	 * Action that's executed when the user presses the page down key.
	 */
	private final PageDownAction m_pageDownAction = new PageDownAction();

	/**
	 * Action that's executed when the user presses the tab key.
	 */
	private final TabAction m_tabAction = new TabAction();

	/**
	 * Action that's executed when the user presses the delete key.
	 */
	private final DeleteAction m_deleteAction = new DeleteAction(false);

	/**
	 * Action that's executed when the user presses the backspace key.
	 */
	private final DeleteAction m_backspaceAction = new DeleteAction(true);

	private long m_lastHighlightedNibble;

	/**
	 * The x coordinate where the mouse was pressed or -1 if it was not pressed
	 * on any data.
	 */
	private int m_dragStartX = -1;

	/**
	 * Flag that indicates whether the selection was right-clicked. Moving the
	 * mouse does not change it then.
	 */
	private boolean m_selectionClicked = false;

	private IColormap m_colormap;

	private Color m_selectionColor = Color.YELLOW;

	/**
	 * Determines whether the bytes inside a column are flipped or not.
	 */
	private boolean m_flipBytes = false;

	/**
	 * Determines whether typed bytes are inserted instead of overwriting the data.
	 */
	private boolean m_insertMode = false;

	/**
	 * Creates a new hex viewer.
	 */
	public JHexView() {

		for (int i = 0; i < m_coloredRanges.length; i++) {
			m_coloredRanges[i] = new ColoredRangeManager();
		}

		// Necessary to receive input
		setFocusable(true);

		setLayout(new BorderLayout());

		// Set the initial font
		setFont(m_font);

		initListeners();

		initHotkeys();

		initScrollbar();
	}

	/**
	 * Calculates current character and row sizes.
	 */
	private void calculateSizes() {

		m_measureGraphics.setFont(m_font);

		m_rowHeight = getRowHeight(m_measureGraphics);
		m_charHeight = getCharHeight(m_measureGraphics);
		m_charWidth = getCharacterWidth(m_measureGraphics);

		// Large characters need more space above the line.
		m_paddingTop = Math.max(16, m_charHeight + 3);
	}

	private void changeBy(final ActionEvent event, final int length) {

		if (m_dataProvider == null) {
			return;
		}

		moveCaretByKey(event, Math.max(0, Math.min(getCurrentNibble() + length, getNibbleCount())), false);
	}

	/**
	 * Moves the caret after a key was pressed. The selection is extended if the
	 * shift key was pressed too, otherwise it is cleared.
	 *
	 * @param event The event of the key.
	 * @param newPosition The new position of the caret.
	 * @param atRowEnd True, if the caret belongs to the row before the new position.
	 */
	private void moveCaretByKey(final ActionEvent event, final long newPosition, final boolean atRowEnd) {

		if ((event.getModifiers() & ActionEvent.SHIFT_MASK) != 0) {
			setSelectionLength(newPosition - getSelectionStart());
		}
		else {
			m_selectionLength = 0;
			setSelectionStart(newPosition);
		}

		m_caretAtRowEnd = atRowEnd;

		scrollToCaret();

		m_caret.show();

		repaint();
	}

	/**
	 * Scrolls just as far as necessary to make the caret visible.
	 */
	private void scrollToCaret() {

		final long newPosition = getCaretRowNibble();

		if (newPosition < 2L * getFirstVisibleByte()) {
			scrollToPosition(newPosition);
		}
		else if (newPosition >= 2L * (getFirstVisibleByte() + getMaximumVisibleBytes())) {

			final long invisibleNibbles = newPosition - 2L * (getFirstVisibleByte() + getMaximumVisibleBytes());

			final long scrollpos = 2L * getFirstVisibleByte() + 2 * m_bytesPerRow + invisibleNibbles;

			scrollToPosition(scrollpos);
		}

		scrollToCaretColumn();
	}

	/**
	 * Scrolls sideways just as far as necessary to make the caret visible.
	 */
	private void scrollToCaretColumn() {

		final int column = (int) (getCaretRowNibble() % (NIBBLES_PER_BYTE * m_bytesPerRow));
		final int left;

		if (m_activeView == Views.HEX_VIEW) {
			left = getHexViewLeft() + m_paddingHexLeft + column * m_charWidth
					+ column / (2 * m_bytesPerColumn) * m_columnSpacing;
		}
		else {
			left = getAsciiViewLeft() + m_paddingAsciiLeft + column / 2 * m_charWidth;
		}

		final int hiddenRight = left + m_charWidth - (getWidth() - m_scrollbar.getWidth());

		// Round up so that the whole character is visible.
		if (left < 0) {
			m_horizontalScrollbar.setValue(m_firstColumn - (-left + m_charWidth - 1) / m_charWidth);
		}
		else if (hiddenRight > 0) {
			m_horizontalScrollbar.setValue(m_firstColumn + (hiddenRight + m_charWidth - 1) / m_charWidth);
		}
	}

	/**
	 * Draws the content of the ASCII panel.
	 *
	 * @param g The graphics context of the hex panel.
	 */
	private void drawAsciiPanel(final Graphics g) {

		if (isDrawnEnabled()) {
			// Choose the right color for the ASCII view
			g.setColor(m_fontColorAscii);
		}
		else {
			g.setColor(!m_disabledColor.equals(m_bgColorAscii) ? m_disabledColor : Color.WHITE);
		}

		final int characterWidth = m_charWidth;

		final int initx = getAsciiViewLeft() + m_paddingAsciiLeft;

		int x = initx;
		int y = m_paddingTop;

		byte[] data = null;
		int bytesToDraw;

		if (m_status == DefinitionStatus.DEFINED) {
			bytesToDraw = getBytesToDraw();

			if (bytesToDraw == 0) {
				// Low views can be scrolled behind the data.
				return;
			}

			data = m_dataProvider.getData(getFirstVisibleByte(), bytesToDraw);
		}
		else {
			bytesToDraw = getMaximumVisibleBytes();
		}

		long currentOffset = getFirstVisibleOffset();

		for (int i = 0; i < bytesToDraw; i++, currentOffset++) {

			if (i != 0 && i % m_bytesPerRow == 0) {
				// If the end of a row is reached, reset the
				// x-coordinate and increase the y-coordinate.
				x = initx;
				y += m_rowHeight;
			}

			if (m_status == DefinitionStatus.DEFINED) {

				char c = (char) (data[i] & 0xFF);

				c = isPrintableCharacter(c) ? c : '.';

				final String dataString = String.valueOf(c);

				if (isDrawnEnabled()) {
					drawByteBackground(g, x, y, 1, currentOffset, data, i, isSelectedOffset(currentOffset, Views.ASCII_VIEW), m_fontColorAscii);
				}
				else {
					g.setColor(!m_disabledColor.equals(m_bgColorAscii) ? m_disabledColor : Color.WHITE);
				}

				g.drawString(dataString, x, y);
			}
			else {
				g.drawString("?", x, y);
			}

			x += characterWidth;
		}
	}

	/**
	 * Draws the background of a byte and selects the color of its text.
	 *
	 * @param g The graphics context of the hex panel.
	 * @param x The x coordinate of the byte.
	 * @param y The y coordinate of the baseline.
	 * @param characters The number of characters of the byte.
	 * @param offset The offset of the byte.
	 * @param data The visible data or null if the data is undefined.
	 * @param index The index of the byte in the visible data.
	 * @param selected True, if the byte is selected. False, otherwise.
	 * @param defaultTextColor The text color of bytes without special colors.
	 */
	private void drawByteBackground(final Graphics g, final int x, final int y, final int characters, final long offset,
			final byte[] data, final int index, final boolean selected, final Color defaultTextColor) {

		final ColoredRange range = findColoredRange(offset);

		final ByteColors colors = range != null ? ByteColors.of(range.getColor(), range.getBackgroundColor())
				: getByteColors(offset, data, index);

		Color textColor = colors == null ? null : colors.getTextColor();
		Color backgroundColor = colors == null ? null : colors.getBackgroundColor();

		if (selected) {

			// Text that belongs to another background can be unreadable on the selection.
			if (m_fontColorSelection != null || backgroundColor != null) {
				textColor = m_fontColorSelection;
			}

			backgroundColor = m_selectionColor;
		}

		if (backgroundColor != null) {
			g.setColor(backgroundColor);
			g.fillRect(x, y - m_charHeight, characters * m_charWidth, m_charHeight + 2);
		}

		g.setColor(textColor != null ? textColor : defaultTextColor);
	}

	/**
	 * Draws a string with every character in its own cell. Drawn as a whole,
	 * the string can be wider than its cells if the screen is scaled.
	 *
	 * @param g The graphics context of the hex panel.
	 * @param text The text to draw.
	 * @param x The x coordinate of the first character.
	 * @param y The y coordinate of the baseline.
	 */
	private void drawCharacters(final Graphics g, final String text, final int x, final int y) {
		for (int i = 0; i < text.length(); i++) {
			g.drawString(text.substring(i, i + 1), x + i * m_charWidth, y);
		}
	}

	/**
	 * Draws the background of the hex panel.
	 *
	 * @param g The graphics context of the hex panel.
	 */
	private void drawBackground(final Graphics g) {

		// Draw the background of the offset view
		g.setColor(m_bgColorOffset);
		g.fillRect(-m_firstColumn * m_charWidth, 0, m_offsetViewWidth, getHeight());

		// Draw the background of the hex view
		g.setColor(m_bgColorHex);
		g.fillRect(-m_firstColumn * m_charWidth + m_offsetViewWidth, 0, m_hexViewWidth, getHeight());

		// Draw the background of the ASCII view
		g.setColor(m_bgColorAscii);
		g.fillRect(-m_firstColumn * m_charWidth + m_hexViewWidth + m_offsetViewWidth, 0, m_firstColumn * m_charWidth + getWidth() - (m_hexViewWidth + m_offsetViewWidth) - m_scrollbar.getWidth(), getHeight() - m_horizontalScrollbar.getHeight());

		// Draw the lines that separate the individual views
		g.setColor(m_separatorColor);
		g.drawLine(-m_firstColumn * m_charWidth + m_offsetViewWidth, 0, -m_firstColumn * m_charWidth + m_offsetViewWidth, getHeight());
		g.drawLine(-m_firstColumn * m_charWidth + m_offsetViewWidth + m_hexViewWidth, 0, -m_firstColumn * m_charWidth + m_offsetViewWidth + m_hexViewWidth, getHeight());
	}

	/**
	 * Draws the caret.
	 *
	 * @param g
	 */
	private void drawCaret(final Graphics g) {

		if (!isEnabled()) {
			return;
		}

		if (!isPositionVisible(getCurrentNibble())) {
			return;
		}

		final int characterSize = m_charWidth;

		if (m_activeView == Views.HEX_VIEW) {
			drawCaretHexWindow(g, characterSize, m_rowHeight);
		}
		else {
			drawCaretAsciiWindow(g, characterSize, m_rowHeight);
		}

	}

	/**
	 * Draws the caret in the ASCII window.
	 *
	 * @param g The graphic context of the ASCII panel.
	 * @param characterWidth The width of a single character.
	 * @param characterHeight The height of a single character.
	 */
	private void drawCaretAsciiWindow(final Graphics g, final int characterWidth, final int characterHeight) {

		final int currentRow = (int) (getCurrentRow() - m_firstRow);
		final int currentColumn = getCurrentColumn();
		final int currentCharacter = currentColumn / 2;

		// Calculate the position of the first character in the row
		final int startLeft = 9 + m_offsetViewWidth + m_hexViewWidth;

		// Calculate the position of the current character in the row
		final int x = -m_firstColumn * m_charWidth + startLeft + currentCharacter * characterWidth;

		// Calculate the position of the row
		final int y = 3 + m_paddingTop - characterHeight + characterHeight * currentRow;

		m_caret.draw(g, m_caretColor, x, y, characterHeight);
	}

	/**
	 * Draws the caret in the hex window.
	 *
	 * @param g The graphic context of the hex panel.
	 * @param characterWidth The width of a single character.
	 * @param characterHeight The height of a single character.
	 */
	private void drawCaretHexWindow(final Graphics g, final int characterWidth, final int characterHeight) {

		final int currentRow = (int) (getCurrentRow() - m_firstRow);
		final int currentColumn = getCurrentColumn();

		// Calculate the position of the first character in the row.
		final int startLeft = 9 + m_offsetViewWidth;

		// Calculate the extra padding between columns.
		final int paddingColumns = currentColumn / (2 * m_bytesPerColumn) * m_columnSpacing;

		// Calculate the position of the character in the row.
		final int x = -m_firstColumn * m_charWidth + startLeft + currentColumn * characterWidth + paddingColumns;

		// Calculate the position of the row.
		final int y = 3 + m_paddingTop - characterHeight + characterHeight * currentRow;

		m_caret.draw(g, m_caretColor, x, y, characterHeight);
	}

	/**
	 * Draws the content of the hex view.
	 *
	 * @param g The graphics context of the hex panel.
	 */
	private void drawHexView(final Graphics g) {

		final int standardSize = 2 * m_charWidth;

		final int firstX = -m_firstColumn * m_charWidth + m_paddingHexLeft + m_offsetViewWidth;

		int x = firstX;
		int y = m_paddingTop;

		boolean evenColumn = true;

		byte[] data = null;
		int bytesToDraw;

		if (m_status == DefinitionStatus.DEFINED) {
			bytesToDraw = getBytesToDraw();

			if (bytesToDraw == 0) {
				// Low views can be scrolled behind the data.
				return;
			}

			data = m_dataProvider.getData(getFirstVisibleByte(), bytesToDraw);
		}
		else {
			bytesToDraw = getMaximumVisibleBytes();
		}

		long currentOffset = getFirstVisibleOffset();

		// Iterate over all bytes in the data set and
		// print their hex value to the hex view.
		for (int i = 0; i < bytesToDraw; i++, currentOffset++) {

			// Position of the byte in the data. It differs from i if bytes are flipped.
			final int dataPosition = (int) (flipPosition(getFirstVisibleByte() + i) - getFirstVisibleByte());
			final long dataOffset = getFirstVisibleOffset() + dataPosition;

			if (i != 0) {
				if (i % m_bytesPerRow == 0) {
					// If the end of a row was reached, reset the x-coordinate
					// and set the y-coordinate to the next row.

					x = firstX;
					y += m_rowHeight;

					evenColumn = true;
				}
				else if (i % m_bytesPerRow % m_bytesPerColumn == 0) {
					// Add some spacing after each column.
					x += m_columnSpacing;

					evenColumn = !evenColumn;
				}
			}

			if (isDrawnEnabled()) {
				drawByteBackground(g, x, y, 2, dataOffset, data, dataPosition, isSelectedOffset(currentOffset, Views.HEX_VIEW),
						evenColumn ? m_fontColorHex1 : m_fontColorHex2);
			}
			else {
				g.setColor(!m_disabledColor.equals(m_bgColorHex) ? m_disabledColor : Color.WHITE);
			}

			if (m_status == DefinitionStatus.DEFINED) {
				// Print the data
				drawCharacters(g, HEX_BYTES[data[dataPosition] & 0xFF], x, y);
			}
			else {
				drawCharacters(g, "??", x, y);
			}

			// Update the position of the x-coordinate
			x += standardSize;
		}
	}

	/**
	 * Draws highlighting of bytes when the mouse hovers over them.
	 *
	 * @param g The graphics context where the highlighting is drawn.
	 */
	private void drawMouseOverHighlighting(final Graphics g) {
		g.setColor(m_colorHighlight);

		m_lastHighlightedNibble = getNibbleAtCoordinate(m_lastMouseX, m_lastMouseY);

		if (m_lastHighlightedNibble == -1) {
			return;
		}

		// Find out in which view the mouse currently resides.
		final Views lastHighlightedView = m_lastMouseX >= getAsciiViewLeft() ? Views.ASCII_VIEW : Views.HEX_VIEW;

		if (lastHighlightedView == Views.HEX_VIEW) {
			// If the mouse is in the hex view just one nibble must be highlighted.
			final Rectangle r = getNibbleBoundsHex(m_lastHighlightedNibble);
			g.fillRect((int) r.getX(), (int) r.getY(), (int) r.getWidth(), (int) r.getHeight());
		}
		else if (lastHighlightedView == Views.ASCII_VIEW) {

			// If the mouse is in the ASCII view it is necessary
			// to highlight two nibbles.

			final long first = 2 * flipPosition(m_lastHighlightedNibble / 2);

			Rectangle r = getNibbleBoundsHex(first);
			g.fillRect((int) r.getX(), (int) r.getY(), (int) r.getWidth(), (int) r.getHeight());

			r = getNibbleBoundsHex(first + 1);
			g.fillRect((int) r.getX(), (int) r.getY(), (int) r.getWidth(), (int) r.getHeight());
		}

		// Highlight the byte in the ASCII panel too.
		final long position = m_lastHighlightedNibble / 2;
		final Rectangle r = getByteBoundsAscii(2 * (lastHighlightedView == Views.HEX_VIEW ? flipPosition(position) : position));
		g.fillRect((int) r.getX(), (int) r.getY(), (int) r.getWidth(), (int) r.getHeight());
	}

	/**
	 * Draws the offsets in the offset view.
	 *
	 * @param g The graphics context of the hex panel.
	 */
	private void drawOffsets(final Graphics g) {
		if (isDrawnEnabled())
		{
			// Choose the right color for the offset text
			g.setColor(m_fontColorOffsets);
		}
		else
		{
			g.setColor(!m_disabledColor.equals(m_bgColorOffset) ? m_disabledColor : Color.WHITE);
		}

		final int x = -m_firstColumn * m_charWidth + 10;

		final int bytesToDraw = getMaximumVisibleBytes();

		// Iterate over the data and print the offsets
		for (int i = 0; i < bytesToDraw; i += m_bytesPerRow) {

			final long address = m_baseAddress + m_firstRow * m_bytesPerRow + i;

			// Offsets must not be wider than their column.
			final String offsetString = isAddressMode64() ? String.format("%016X", address) : String.format("%08X", (int) address);
			final int currentRow = i / m_bytesPerRow;

			drawCharacters(g, offsetString, x, m_paddingTop + currentRow * m_rowHeight);
		}
	}

	/**
	 * Checks a new base address.
	 *
	 * @param baseAddress The base address to check.
	 */
	private static void checkBaseAddress(final long baseAddress) {
		if (baseAddress < 0) {
			throw new IllegalArgumentException("Error: Base address can't be negative");
		}
	}

	/**
	 * Checks the level of a colored range.
	 *
	 * @param level The level to check.
	 */
	private void checkLevel(final int level) {
		if (level < 0 || level >= m_coloredRanges.length) {
			throw new IllegalArgumentException("Error: Invalid level");
		}
	}

	private ColoredRange findColoredRange(final long currentOffset) {

		for (final ColoredRangeManager element : m_coloredRanges) {

			final ColoredRange range = element.findRangeWith(currentOffset);

			if (range != null) {
				return range;
			}
		}

		return null;
	}

	/**
	 * Converts between the position of a byte in the data and the position
	 * where it is shown in the hex view. The two differ if the bytes inside a
	 * column are flipped. The conversion is the same in both directions.
	 *
	 * @param position The position relative to the start of the data.
	 *
	 * @return The converted position.
	 */
	private long flipPosition(final long position) {

		if (!m_flipBytes || m_dataProvider == null || position >= m_dataProvider.getDataLength()) {
			return position;
		}

		final long rowStart = position - position % m_bytesPerRow;
		final long columnStart = position - (position - rowStart) % m_bytesPerColumn;

		// The last column of a row or of the data can be incomplete.
		final long columnEnd = Math.min(columnStart + m_bytesPerColumn,
				Math.min(rowStart + m_bytesPerRow, m_dataProvider.getDataLength()));

		return columnStart + columnEnd - 1 - position;
	}

	/**
	 * Converts a range of bytes like flipPosition() converts a single byte.
	 *
	 * @param first The position of the first byte.
	 * @param last The position of the last byte.
	 *
	 * @return The lowest and the highest converted position. There are other
	 * bytes between them if the range does not consist of complete columns.
	 */
	private long[] flipRange(final long first, final long last) {

		long newFirst = Long.MAX_VALUE;
		long newLast = 0;

		// Bytes stay inside their column, so only the outer columns matter.
		for (int i = 0; i < m_bytesPerColumn && first + i <= last; i++) {
			newFirst = Math.min(newFirst, flipPosition(first + i));
			newLast = Math.max(newLast, flipPosition(last - i));
		}

		return new long[] { newFirst, newLast };
	}

	/**
	 * Returns the positions of the first and the last selected byte in the data.
	 * Something must be selected.
	 */
	private long[] getSelectedRange() {

		// Half a selected byte counts as a selected byte.
		final long first = Math.min(m_selectionStart, getCurrentNibble()) / 2;
		final long last = (Math.max(m_selectionStart, getCurrentNibble()) - 1) / 2;

		// Only the hex view flips bytes.
		return m_activeView == Views.HEX_VIEW ? flipRange(first, last) : new long[] { first, last };
	}

	/**
	 * Returns the left coordinate of the ASCII view.
	 *
	 * @return The left coordinate of the ASCII view.
	 */
	private int getAsciiViewLeft() {
		return getHexViewLeft() + getHexViewWidth();
	}

	/**
	 * Returns the bounds of a byte in the ASCII view.
	 *
	 * @param position The index of one of the nibbles that belong to the byte.
	 *
	 * @return The bounds of the byte in the ASCII view.
	 */
	private Rectangle getByteBoundsAscii(final long position) {

		if (position < 2L * getFirstVisibleByte()) {
			return new Rectangle(-1, -1, -1, -1);
		}

		if (position > 2L * getFirstVisibleByte() + 2 * getMaximumVisibleBytes()) {
			return new Rectangle(-1, -1, -1, -1);
		}

		final int relativePosition = (int) (position - 2L * getFirstVisibleByte()) / 2;

		final int row = relativePosition / m_bytesPerRow;
		final int character = relativePosition % m_bytesPerRow;

		final int x = getAsciiViewLeft() + m_paddingAsciiLeft + character * m_charWidth;
		final int y = m_paddingTop - m_charHeight + row * m_rowHeight;

		return new Rectangle(x, y, m_charWidth, m_charHeight);
	}

	/**
	 * Returns the colors of a byte according to the rule of the program.
	 *
	 * @param offset The offset of the byte.
	 * @param data The visible data or null if the data is undefined.
	 * @param index The index of the byte in the visible data.
	 *
	 * @return The colors or null to use the default colors.
	 */
	private ByteColors getByteColors(final long offset, final byte[] data, final int index) {
		return m_colormap == null || data == null ? null : m_colormap.getColors(offset, data[index] & 0xFF);
	}

	/**
	 * Returns the number of bytes that need to be displayed.
	 *
	 * @return The number of bytes that need to be displayed.
	 */
	private int getBytesToDraw() {

		final long restBytes = m_dataProvider.getDataLength() - getFirstVisibleByte();

		return (int) Math.max(0, Math.min(getMaximumVisibleBytes(), restBytes));
	}

	/**
	 * Determines whether the data provider has all visible bytes.
	 *
	 * @return True, if the visible bytes can be drawn. False, otherwise.
	 */
	private boolean hasVisibleData() {

		final int bytesToDraw = getBytesToDraw();

		return bytesToDraw == 0 || m_dataProvider.hasData(getFirstVisibleByte(), bytesToDraw);
	}

	/**
	 * Asks for missing data again after the visible area or the data changed.
	 */
	private void checkMissingData() {

		if (!m_waitingForData || m_dataProvider == null) {
			return;
		}

		if (hasVisibleData()) {
			showAvailableData();
		}
		else if (isDisplayable()) {
			// The timer was stopped if the data provider gave up on other data.
			m_updateTimer.start();
		}
	}

	/**
	 * Returns the position of the caret at a byte in the active view.
	 *
	 * @param offset The offset of the byte.
	 *
	 * @return The index of the first nibble of the byte.
	 */
	private long getCaretPosition(final long offset) {

		final long position = offset - m_baseAddress;

		// Only the hex view flips bytes.
		return CHARACTERS_PER_BYTE * (m_activeView == Views.HEX_VIEW ? flipPosition(position) : position);
	}

	/**
	 * Returns the width of the widest character on the given graphics context.
	 *
	 * @param g The graphics context.
	 *
	 * @return The width that is used for every character.
	 */
	private int getCharacterWidth(final Graphics g) {

		int width = 1;

		// If the characters have different widths, there must be space for all of them.
		for (char c = '!'; c <= '~'; c++) {
			width = Math.max(width, (int) g.getFontMetrics().getStringBounds(String.valueOf(c), g).getWidth());
		}

		return width;
	}

	/**
	 * Determines the height of a character in a graphical context.
	 *
	 * @param g The graphical context.
	 *
	 * @return The height of a character in the graphical context.
	 */
	private int getCharHeight(final Graphics g) {
		return g.getFontMetrics().getAscent();
	}

	/**
	 * Returns the size of a hex view column in pixels (includes column spacing).
	 *
	 * @return The size of a hex view column in pixels.
	 */
	private int getColumnSize() {
		return NIBBLES_PER_BYTE * m_bytesPerColumn * m_charWidth + m_columnSpacing;
	}

	/**
	 * Returns the number of columns in a row. The last one can be incomplete.
	 *
	 * @return The number of columns in a row.
	 */
	private int getColumnsPerRow() {
		return (m_bytesPerRow + m_bytesPerColumn - 1) / m_bytesPerColumn;
	}

	/**
	 * Returns the column of the byte at the current position.
	 *
	 * @return The column of the byte at the current position.
	 */
	private int getCurrentColumn() {
		return (int) (getCurrentNibble() % (NIBBLES_PER_BYTE * m_bytesPerRow));
	}

	/**
	 * Returns the nibble at the caret position.
	 *
	 * @return The nibble at the care position.
	 */
	private long getCurrentNibble() {
		return getSelectionStart() + getSelectionLength();
	}

	/**
	 * Returns the row of the byte at the current position.
	 *
	 * @return The row of the byte at the current position.
	 */
	private long getCurrentRow() {
		return getCurrentNibble() / (NIBBLES_PER_BYTE * m_bytesPerRow);
	}

	/**
	 * Returns a nibble in the row where the user expects the caret. After a row
	 * was selected up to its end, the caret is at the start of the next row.
	 *
	 * @return The nibble at the caret position or the last nibble of the selected row.
	 */
	private long getCaretRowNibble() {

		final long position = getCurrentNibble();

		return m_caretAtRowEnd && position > 0 && getCurrentColumn() == 0 ? position - 1 : position;
	}

	/**
	 * Returns the number of bytes before the first visible byte.
	 *
	 * @return The number of bytes before the first visible byte.
	 */
	private long getEarlierBytes() {
		return m_firstRow * m_bytesPerRow;
	}

	/**
	 * Returns the first visible byte.
	 *
	 * @return The first visible byte.
	 */
	private long getFirstVisibleByte() {
		return m_firstRow * m_bytesPerRow;
	}

	/**
	 * Returns the left position of the hex view.
	 *
	 * @return The left position of the hex view.
	 */
	private int getHexViewLeft() {
		return -m_firstColumn * m_charWidth + m_offsetViewWidth;
	}

	/**
	 * Returns the maximum number of visible bytes.
	 *
	 * @return The maximum number of visible bytes.
	 */
	private int getMaximumVisibleBytes() {
		return getNumberOfVisibleRows() * m_bytesPerRow;
	}

	/**
	 * Returns the index of the nibble below given coordinates.
	 *
	 * @param x The x coordinate.
	 * @param y The y coordinate.
	 *
	 * @return The nibble index at the coordinates or -1 if there is no
	 * nibble at the coordinates.
	 */
	private long getNibbleAtCoordinate(final int x, final int y) {

		if (m_dataProvider == null) {
			return -1;
		}

		if (x < getHexViewLeft() + m_paddingHexLeft) {
			return -1;
		}

		if (y >= m_paddingTop - m_charHeight) {

			if (x >= getHexViewLeft() && x < getHexViewLeft() + getHexViewWidth()) {
				// Cursor is in hex view
				return getNibbleAtCoordinatesHex(x, y);
			}
			else if (x >= getAsciiViewLeft()) {
				// Cursor is in ASCII view
				return getNibbleAtCoordinatesAscii(x, y);
			}
		}

		return -1;
	}

	/**
	 * Returns the index of the nibble below given coordinates in the ASCII view.
	 *
	 * @param x The x coordinate.
	 * @param y The y coordinate.
	 *
	 * @return The nibble index at the coordinates or -1 if there is no
	 * nibble at the coordinates.
	 */
	private long getNibbleAtCoordinatesAscii(final int x, final int y) {

		// Normalize the x coordinate to inside the ASCII view
		final int normalizedX = x - (getAsciiViewLeft() + m_paddingAsciiLeft);

		if (normalizedX < 0) {
			return -1;
		}

		// Find the row at the coordinate
		final int row = (y - (m_paddingTop - m_charHeight)) / m_rowHeight;

		final long earlierPositions = 2L * getEarlierBytes();

		if (normalizedX / m_charWidth >= m_bytesPerRow) {
			return -1;
		}

		final int character = 2 * (normalizedX / m_charWidth);

		final long position = earlierPositions + 2 * row * m_bytesPerRow + character;

		if (position >= getNibbleCount()) {
			return -1;
		}
		else {
			return position;
		}
	}

	/**
	 * Returns the index of the nibble below given coordinates in the hex view.
	 *
	 * @param x The x coordinate.
	 * @param y The y coordinate.
	 *
	 * @return The nibble index at the coordinates or -1 if there is no
	 * nibble at the coordinates.
	 */
	private long getNibbleAtCoordinatesHex(final int x, final int y) {

		// Normalize the x coordinate to inside the hex view
		final int normalizedX = x - (getHexViewLeft() + m_paddingHexLeft);

		final int columnSize = getColumnSize();

		// Find the column at the specified coordinate.
		final int column = normalizedX / columnSize;

		// Return if the cursor is at the spacing at the end of a line.
		if (column >= getColumnsPerRow()) {
			return -1;
		}

		// Find the coordinate relative to the beginning of the column.
		final int xInColumn = normalizedX % columnSize;

		// Find the nibble inside the column.
		final int nibbleInColumn = xInColumn / m_charWidth;

		// Return if the cursor is in the spacing between columns.
		if (nibbleInColumn >= 2 * m_bytesPerColumn) {
			return -1;
		}

		// Return if the cursor is behind an incomplete column.
		if (2 * column * m_bytesPerColumn + nibbleInColumn >= 2 * m_bytesPerRow) {
			return -1;
		}

		// Find the row at the coordinate
		final int row = (y - (m_paddingTop - m_charHeight)) / m_rowHeight;

		final long earlierPositions = 2L * getEarlierBytes();

		final long position = earlierPositions + 2 * (row * m_bytesPerRow + column * m_bytesPerColumn) + nibbleInColumn;

		if (position >= getNibbleCount()) {
			return -1;
		}
		else {
			return position;
		}
	}

	/**
	 * Returns the bounds of a nibble in the hex view.
	 *
	 * @param position The index of the nibble.
	 *
	 * @return The bounds of the nibble in the hex view.
	 */
	private Rectangle getNibbleBoundsHex(final long position) {

		if (position < 2L * getFirstVisibleByte()) {
			return new Rectangle(-1, -1, -1, -1);
		}

		if (position > 2L * getFirstVisibleByte() + 2 * getMaximumVisibleBytes()) {
			return new Rectangle(-1, -1, -1, -1);
		}

		final int relativePosition = (int) (position - 2L * getFirstVisibleByte());

		final int columnSize = getColumnSize();

		final int row = relativePosition / (2 * m_bytesPerRow);
		final int column = relativePosition % (2 * m_bytesPerRow) / (2 * m_bytesPerColumn);
		final int nibble = relativePosition % (2 * m_bytesPerRow) % (2 * m_bytesPerColumn);

		final int x = getHexViewLeft() + m_paddingHexLeft + column * columnSize + nibble * m_charWidth;
		final int y = m_paddingTop - m_charHeight + row * m_rowHeight;

		return new Rectangle(x, y, m_charWidth, m_charHeight);
	}

	/**
	 * Returns the number of nibbles in the current data set.
	 *
	 * @return The number of nibbles in the current data set.
	 */
	private long getNibbleCount() {
		return NIBBLES_PER_BYTE * m_dataProvider.getDataLength();
	}

	/**
	 * Returns the number of visible rows.
	 *
	 * @return The number of visible rows.
	 */
	private int getNumberOfVisibleRows() {
		final int rawHeight = getHeight() - m_paddingTop - m_horizontalScrollbar.getHeight();
		return rawHeight / m_rowHeight + (rawHeight % m_rowHeight == 0 ? 0 : 1);
	}

	/**
	 * Determines the height of the current font in a graphical context.
	 *
	 * @param g The graphical context.
	 *
	 * @return The height of the current font in the graphical context.
	 */
	private int getRowHeight(final Graphics g) {
		return g.getFontMetrics().getHeight();
	}

	private long getSelectionStart() {
		return m_selectionStart;
	}

	/**
	 * Initializes the keys that can be used by the user inside
	 * the component.
	 */
	private void initHotkeys() {

		// Don't change focus on TAB
		setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, new HashSet<KeyStroke>());

		final InputMap inputMap = this.getInputMap();
		final ActionMap actionMap = this.getActionMap();

		inputMap.put(KeyStroke.getKeyStroke("LEFT"), "LEFT");
		actionMap.put("LEFT", m_leftAction);

		inputMap.put(KeyStroke.getKeyStroke("shift LEFT"), "shift LEFT");
		actionMap.put("shift LEFT", m_leftAction);

		inputMap.put(KeyStroke.getKeyStroke("RIGHT"), "RIGHT");
		actionMap.put("RIGHT", m_rightAction);

		inputMap.put(KeyStroke.getKeyStroke("shift RIGHT"), "shift RIGHT");
		actionMap.put("shift RIGHT", m_rightAction);

		inputMap.put(KeyStroke.getKeyStroke("UP"), "UP");
		actionMap.put("UP", m_upAction);

		inputMap.put(KeyStroke.getKeyStroke("shift UP"), "shift UP");
		actionMap.put("shift UP", m_upAction);

		inputMap.put(KeyStroke.getKeyStroke("DOWN"), "DOWN");
		actionMap.put("DOWN", m_downAction);

		inputMap.put(KeyStroke.getKeyStroke("shift DOWN"), "shift DOWN");
		actionMap.put("shift DOWN", m_downAction);

		inputMap.put(KeyStroke.getKeyStroke("PAGE_DOWN"), "PAGE_DOWN");
		actionMap.put("PAGE_DOWN", m_pageDownAction);

		inputMap.put(KeyStroke.getKeyStroke("shift PAGE_DOWN"), "shift PAGE_DOWN");
		actionMap.put("shift PAGE_DOWN", m_pageDownAction);

		inputMap.put(KeyStroke.getKeyStroke("PAGE_UP"), "PAGE_UP");
		actionMap.put("PAGE_UP", m_pageUpAction);

		inputMap.put(KeyStroke.getKeyStroke("shift PAGE_UP"), "shift PAGE_UP");
		actionMap.put("shift PAGE_UP", m_pageUpAction);

		inputMap.put(KeyStroke.getKeyStroke("TAB"), "TAB");
		actionMap.put("TAB", m_tabAction);

		for (final String shift : new String[] { "", "shift " }) {

			// Some systems have separate codes for the arrow keys of the number pad.
			for (final String arrow : new String[] { "LEFT", "RIGHT", "UP", "DOWN" }) {
				inputMap.put(KeyStroke.getKeyStroke(shift + "KP_" + arrow), shift + arrow);
			}

			inputMap.put(KeyStroke.getKeyStroke(shift + "HOME"), shift + "HOME");
			actionMap.put(shift + "HOME", new RowAction(false));

			inputMap.put(KeyStroke.getKeyStroke(shift + "END"), shift + "END");
			actionMap.put(shift + "END", new RowAction(true));

			inputMap.put(KeyStroke.getKeyStroke(shift + "ctrl HOME"), shift + "ctrl HOME");
			actionMap.put(shift + "ctrl HOME", new DataAction(false));

			inputMap.put(KeyStroke.getKeyStroke(shift + "ctrl END"), shift + "ctrl END");
			actionMap.put(shift + "ctrl END", new DataAction(true));
		}

		inputMap.put(KeyStroke.getKeyStroke("DELETE"), "DELETE");
		actionMap.put("DELETE", m_deleteAction);

		inputMap.put(KeyStroke.getKeyStroke("BACK_SPACE"), "BACK_SPACE");
		actionMap.put("BACK_SPACE", m_backspaceAction);

	}

	/**
	 * Initializes all internal listeners.
	 */
	private void initListeners() {

		// Add the input listeners
		addMouseListener(m_listener);
		addMouseMotionListener(m_listener);
		addMouseWheelListener(m_listener);
		addFocusListener(m_listener);
		addComponentListener(m_listener);
		addKeyListener(m_listener);

	}

	/**
	 * Creates and initializes the scroll bar that is used to scroll
	 * through the data.
	 */
	private void initScrollbar() {
		m_scrollbar.addAdjustmentListener(m_listener);

		add(m_scrollbar, BorderLayout.EAST);

		m_horizontalScrollbar.addAdjustmentListener(m_listener);

		add(m_horizontalScrollbar, BorderLayout.SOUTH);
	}

	/**
	 * Determines whether the user can insert and delete bytes at the moment.
	 *
	 * @return True, if bytes can be inserted and deleted. False, otherwise.
	 */
	private boolean canResizeData() {
		return m_insertMode && isEnabled() && m_status == DefinitionStatus.DEFINED && m_dataProvider != null
				&& m_dataProvider.isEditable() && m_dataProvider.isResizable();
	}

	/**
	 * Checks whether a byte can be changed. If it is missing, it is shown so
	 * that the missing data is requested.
	 *
	 * @param position The position of the byte. It can be behind the last byte.
	 *
	 * @return True, if the byte can be changed. False, otherwise.
	 */
	private boolean checkEditPosition(final long position) {

		final long lastPosition = m_dataProvider.getDataLength() - 1;

		if (lastPosition == -1 || m_dataProvider.hasData(Math.min(position, lastPosition), 1)) {
			return true;
		}

		moveCaret(getCaretPosition(m_baseAddress + position));

		return false;
	}

	/**
	 * Deletes the selected bytes and clears the selection. If bytes are flipped,
	 * they are not always next to each other in the data.
	 */
	private void deleteSelection() {

		if (m_selectionLength == 0) {
			return;
		}

		final long[] range = getSelectedRange();

		// Start and end of every block of selected bytes, the last block first.
		final Deque<long[]> blocks = new ArrayDeque<long[]>();

		if (range[1] - range[0] + 1 == getSelectedByteCount()) {
			blocks.push(range);
		}
		else {
			for (long i = range[0]; i <= range[1]; i++) {

				if (i > range[0] + m_bytesPerColumn && i < range[1] - m_bytesPerColumn) {
					// Only the outer columns can have bytes that are not selected.
					i = range[1] - m_bytesPerColumn;
					blocks.peek()[1] = i;
				}
				else if (isSelectedOffset(m_baseAddress + i, Views.ASCII_VIEW)) {

					if (!blocks.isEmpty() && blocks.peek()[1] == i - 1) {
						blocks.peek()[1] = i;
					}
					else {
						blocks.push(new long[] { i, i });
					}
				}
			}
		}

		// The listeners are notified after the edit.
		m_selectionStart = Math.min(m_selectionStart, getCurrentNibble()) / 2 * 2;
		m_selectionLength = 0;

		for (final long[] block : blocks) {
			m_dataProvider.deleteData(block[0], block[1] - block[0] + 1);
		}
	}

	/**
	 * Moves the caret after bytes were inserted or deleted.
	 *
	 * @param position The position of the byte in the data.
	 * @param digit 0 for the first digit of the byte, 1 for the second digit.
	 */
	private void finishResizing(final long position, final int digit) {

		// Not all data providers report changes that were made by the view.
		setScrollBarMaximum();

		m_selectionLength = 0;
		setSelectionStart(getCaretPosition(m_baseAddress + position) + digit);
		scrollToCaret();

		m_caret.show();

		repaint();
	}

	/**
	 * Determines whether offsets are shown with 16 digits.
	 *
	 * @return True, if offsets have 16 digits. False, if they have 8 digits.
	 */
	private boolean isAddressMode64() {

		if (m_addressMode != AddressMode.AUTO) {
			return m_addressMode == AddressMode.BIT64;
		}

		final long dataLength = m_dataProvider == null ? 0 : m_dataProvider.getDataLength();

		// The empty rows after the data have offsets, too.
		return m_baseAddress > MAX_SIZE_32BIT - dataLength - getMaximumVisibleBytes();
	}

	/**
	 * Determines whether the normal colors are used. The view looks disabled
	 * while data is missing, but it must be possible to leave the missing data.
	 *
	 * @return True, to use the normal colors. False, to use the colors of a disabled view.
	 */
	private boolean isDrawnEnabled() {
		return isEnabled() && !m_waitingForData;
	}

	/**
	 * Returns the name of the font that is used to draw all data.
	 *
	 * @return The name of a font whose characters all have the same width.
	 */
	private static String getMonospaceFont() {

		for (final Font font : GraphicsEnvironment.getLocalGraphicsEnvironment().getAllFonts()) {
			if (font.getName().equals("Courier New")) {
				return "Courier New";
			}
		}

		return Font.MONOSPACED;
	}

	/**
	 * Determines whether a character can be shown.
	 *
	 * @param c The character.
	 *
	 * @return True, if the character is visible or a space. False, otherwise.
	 */
	private static boolean isPrintableCharacter(final char c) {

		final Character.UnicodeBlock block = Character.UnicodeBlock.of(c);

		return !Character.isISOControl(c) && c != KeyEvent.CHAR_UNDEFINED
				&& block != null && block != Character.UnicodeBlock.SPECIALS;
	}

	/**
	 * Determines whether data to be displayed is available.
	 *
	 * @return True, if data is available. False, otherwise.
	 */
	private boolean isDataAvailable() {
		return m_dataProvider != null;
	}

	private boolean isInsideAsciiView(final int x, final int y) {
		return y >= m_paddingTop - m_charHeight && x >= getAsciiViewLeft();
	}

	private boolean isInsideHexView(final int x, final int y) {
		return y >= m_paddingTop - m_charHeight && x >= getHexViewLeft() && x < getHexViewLeft() + getHexViewWidth();
	}

	/**
	 * Determines whether a certain position is visible in the view.
	 *
	 * @param position The position in question.
	 *
	 * @return True, if the position is visible. False, otherwise.
	 */
	private boolean isPositionVisible(final long position) {

		final long firstVisible = getFirstVisibleByte();
		final long lastVisible = firstVisible + getMaximumVisibleBytes();

		return position >= 2L * firstVisible && position < 2L * lastVisible;
	}

	/**
	 * Determines whether the byte shown at an offset of a view is selected.
	 *
	 * The selection refers to the view that is active. If the bytes in the hex
	 * view are flipped, the same bytes are at other offsets in the other view.
	 *
	 * @param offset The offset where the byte is shown.
	 * @param view The view where the byte is shown.
	 *
	 * @return True, if the byte is selected. False, otherwise.
	 */
	private boolean isSelectedOffset(final long offset, final Views view) {

		final long position = offset - m_baseAddress;
		final long currentOffset = view == m_activeView ? position : flipPosition(position);

		if (getSelectionLength() == 0) {
			return false;
		}
		else if (getSelectionLength() > 0) {
			return currentOffset >= getSelectionStart() / 2 && 2 * currentOffset < getSelectionStart() + getSelectionLength();
		}
		else {
			return currentOffset >= (getSelectionStart() + getSelectionLength()) / 2 && 2 * currentOffset < getSelectionStart();
		}
	}

	/**
	 * Scrolls the scroll bar so that it matches the given position.
	 *
	 * @param position The position to scroll to.
	 */
	private void scrollToPosition(final long position) {
		scrollToRow(position / (2 * m_bytesPerRow));
	}

	/**
	 * Scrolls until the given row is at the top or the end of the data is reached.
	 *
	 * @param row The row to scroll to.
	 */
	private void scrollToRow(final long row) {

		// The scroll bar can be less precise, so its value is not used for the row.
		m_firstRow = Math.max(0, Math.min(row, m_lastFirstRow));
		m_scrollbar.setValue((int) (m_firstRow / m_rowsPerScrollStep));

		checkMissingData();

		repaint();
	}

	/**
	 * Clears the selection and moves the caret.
	 *
	 * @param newPosition The new position of the caret.
	 */
	private void moveCaret(final long newPosition) {
		m_selectionLength = 0; // setCurrentPosition notifies the listeners.
		setCurrentPosition(newPosition);
		scrollToCaretColumn();
		repaint();
	}

	/**
	 * Moves the current position of the caret and notifies the listeners
	 * about the position change.
	 *
	 * @param newPosition The new position of the caret.
	 */
	private void setCurrentPosition(final long newPosition) {
		//setSelectionStart(newPosition);
		m_selectionStart = newPosition; // Avoid notifying twice

		if (!isPositionVisible(getSelectionStart())) {
			scrollToPosition(getSelectionStart());
		}

		notifySelectionChanged();
	}

	/**
	 * Notifies the listeners about the current caret and selection.
	 */
	private void notifySelectionChanged() {

		m_notifiedDataLength = m_dataProvider == null ? 0 : m_dataProvider.getDataLength();
		m_caretAtRowEnd = false;

		// The user must be able to see where the caret moved.
		m_caret.show();

		final long offset = getFirstSelectedOffset();
		final long byteCount = getSelectedByteCount();

		for (final IHexViewListener listener : m_listeners) {
			listener.selectionChanged(offset, byteCount);
		}
	}

	/**
	 * Notifies the listeners after other bytes were moved below the caret and the
	 * selection because the bytes in the columns changed.
	 */
	private void notifyColumnsChanged() {

		// Only the hex view flips bytes.
		if (m_dataProvider != null && m_activeView == Views.HEX_VIEW) {
			notifySelectionChanged();
		}
	}

	/**
	 * Updates the maximum scroll range of the scroll bar depending
	 * on the number of bytes in the current data set.
	 */
	private void setScrollBarMaximum() {

		// The size of the data can change the number of digits of the offsets.
		final int oldOffsetViewWidth = m_offsetViewWidth;

		updateOffsetViewWidth();

		if (m_offsetViewWidth != oldOffsetViewWidth) {
			revalidate();
		}

		if (m_dataProvider == null) {
			m_firstRow = 0;
			m_lastFirstRow = 0;
			m_rowsPerScrollStep = 1;
			m_scrollbar.setValues(0, 1, 0, 1);
			m_horizontalScrollbar.setMaximum(1);
		}
		else {
			final int visibleRows = getNumberOfVisibleRows();

			final long dataLength = m_dataProvider.getDataLength();
			final long totalRows = dataLength / m_bytesPerRow + (dataLength % m_bytesPerRow == 0 ? 0 : 1);
			final long scrollRange = 2 + totalRows - visibleRows;

			m_scrollbar.setEnabled(scrollRange >= 0);

			m_lastFirstRow = Math.max(0, scrollRange - 1);
			m_firstRow = Math.min(m_firstRow, m_lastFirstRow);
			m_rowsPerScrollStep = m_lastFirstRow / MAX_SCROLL_STEPS + 1;

			// Round up so that the last step reaches the last row.
			final long steps = (m_lastFirstRow + m_rowsPerScrollStep - 1) / m_rowsPerScrollStep;

			m_scrollbar.setValues((int) (m_firstRow / m_rowsPerScrollStep), 1, 0, (int) steps + 1);

			// Clicks beside the knob scroll a page, but keep one row visible.
			m_scrollbar.setBlockIncrement((int) Math.max(1, (visibleRows - 1) / m_rowsPerScrollStep));

			// The width does not depend on the current scroll position.
			final int totalWidth = m_offsetViewWidth + m_hexViewWidth + m_paddingAsciiLeft + m_charWidth * m_bytesPerRow;

			final int realWidth = getWidth() - m_scrollbar.getWidth();

			m_horizontalScrollbar.setBlockIncrement(Math.max(1, realWidth / m_charWidth - 1));

			if (realWidth >= totalWidth) {
				m_horizontalScrollbar.setValue(0);
				m_horizontalScrollbar.setEnabled(false);
			}
			else {
				// Round up so that the last character is completely visible.
				final int hiddenColumns = (totalWidth - realWidth + m_charWidth - 1) / m_charWidth;

				m_horizontalScrollbar.setMaximum(hiddenColumns + 1);
				m_horizontalScrollbar.setEnabled(true);
			}
		}
	}

	private void setSelectionStart(final long selectionStart) {
		m_selectionStart = selectionStart;

		notifySelectionChanged();
	}

	/**
	 * Moves the caret and the selection back into the data after it shrank.
	 */
	private void limitSelection() {

		if (m_dataProvider == null) {
			return;
		}

		final long newStart = Math.min(m_selectionStart, getNibbleCount());
		final long newEnd = Math.min(getCurrentNibble(), getNibbleCount());

		if (newStart != m_selectionStart || newEnd != getCurrentNibble()) {
			m_selectionLength = newEnd - newStart;
			setSelectionStart(newStart); // Notifies the listeners.
		}
	}

	/**
	 * Converts the caret position and the selection after the active view
	 * changed so that they refer to the same bytes as before. If these bytes
	 * are not next to each other in the new view, the selection is cleared.
	 */
	private void convertSelection() {

		// Used if nothing is selected afterwards.
		long newStart = 2 * flipPosition(getCurrentNibble() / 2);
		long newLength = 0;

		if (m_selectionLength != 0) {

			final long first = Math.min(m_selectionStart, getCurrentNibble()) / 2;
			final long last = (Math.max(m_selectionStart, getCurrentNibble()) - 1) / 2;

			final long[] flipped = flipRange(first, last);

			if (flipped[1] - flipped[0] == last - first) {
				newStart = 2 * (m_selectionLength > 0 ? flipped[0] : flipped[1] + 1);
				newLength = 2 * (last - first + 1) * (m_selectionLength > 0 ? 1 : -1);
			}
		}

		m_selectionLength = newLength;
		setSelectionStart(newStart); // Notifies the listeners.
	}

	private void updateHexViewWidth() {
		m_hexViewWidth = 15 + NIBBLES_PER_BYTE * m_bytesPerRow * m_charWidth + getColumnsPerRow() * m_columnSpacing;
	}

	/**
	 * Calculates and sets the size of the offset view depending on the
	 * currently selected address mode.
	 */
	private void updateOffsetViewWidth() {
		final int addressBytes = isAddressMode64() ? 16 : 8;
		m_offsetViewWidth = PADDING_OFFSETVIEW + m_charWidth * addressBytes;
	}

	/**
	 * Paints the hex window.
	 */
	@Override
	protected void paintComponent(final Graphics gx) {
		super.paintComponent(gx);

		// Swing already buffers the output at the resolution of the screen.
		final Graphics g = gx.create();

		try {
			g.setFont(m_font);
			smoothText(g);
			drawContent(g);
		}
		finally {
			g.dispose();
		}
	}

	/**
	 * Turns on smooth text, using the settings of the desktop if there are any.
	 *
	 * @param g The graphics context of the hex panel.
	 */
	private static void smoothText(final Graphics g) {

		if (!(g instanceof Graphics2D)) {
			return;
		}

		final Graphics2D g2d = (Graphics2D) g;

		g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

		final Object desktopHints = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");

		if (desktopHints instanceof Map) {
			g2d.addRenderingHints((Map<?, ?>) desktopHints);
		}
	}

	/**
	 * Draws everything but the scroll bars.
	 *
	 * @param g The graphics context of the hex panel.
	 */
	private void drawContent(final Graphics g) {

		// Draw the background of the hex panel
		drawBackground(g);

		// Draw the offsets column
		drawOffsets(g);

		if (isEnabled()) {
			// Only draw the cursor "shadow" if the component is enabled.
			drawMouseOverHighlighting(g);
		}

		// If the component has defined data, it can be drawn.
		if (m_status == DefinitionStatus.DEFINED && m_dataProvider != null) {

			if (!hasVisibleData()) {

				// At this point the component wants to draw data but the data
				// provider does not have the data yet. The hope is that the data
				// provider can reload the data. Until this happens, set the
				// component's status to UNDEFINED and create a timer that
				// periodically rechecks if the missing data is finally available.

				setDefinitionStatus(DefinitionStatus.UNDEFINED); // Stops the old timer.

				m_waitingForData = true;

				m_updateTimer = new Timer(1000, new WaitingForDataAction());
				m_updateTimer.setRepeats(true);
				m_updateTimer.start();

				return;
			}
		}

		if (isDataAvailable() || m_status == DefinitionStatus.UNDEFINED) {
			// Draw the hex data
			drawHexView(g);

			// Draw the ASCII data
			drawAsciiPanel(g);

			// Show the caret if necessary
			if (m_caret.isVisible() && hasFocus() && isPositionVisible(getCurrentNibble())) {
				drawCaret(g);
			}
		}
	}

	/**
	 * Adds a new event listener to the list of event listeners.
	 *
	 * @param listener The new event listener.
	 *
	 * @throws NullPointerException Thrown if the listener argument is null.
	 */
	public void addHexListener(final IHexViewListener listener) {

		if (listener == null) {
			throw new NullPointerException("Error: Listener can't be null");
		}

		// Avoid duplicates
		if (!m_listeners.contains(listener)) {
			m_listeners.add(listener);
		}
	}

	/**
	 * Removes the data from the view.
	 */
	public void clearData() {
		setData((IDataProvider) null);
	}

	/**
	 * Clears the selection. The caret does not move.
	 */
	public void clearSelection() {

		if (m_selectionLength != 0) {

			m_selectionStart = getCurrentNibble();
			m_selectionLength = 0;

			notifySelectionChanged();

			repaint();
		}
	}

	/**
	 * Colorizes a range of bytes on level 0, which is shown on top of all other
	 * levels. The new colors replace the colors these bytes had on this level.
	 *
	 * @param offset The start offset of the byte range, including the base address.
	 * @param size The number of bytes in the range.
	 * @param color The text color or null to keep the default.
	 * @param bgcolor The background color or null to keep the default.
	 *
	 * @throws IllegalArgumentException Thrown if offset is negative or size is not positive.
	 */
	public void colorize(final long offset, final long size, final Color color, final Color bgcolor) {
		colorize(0, offset, size, color, bgcolor);
	}

	/**
	 * Colorizes a range of bytes in special colors. To keep the default text or
	 * background color, it is possible to pass null as these colors. The new
	 * colors replace the colors these bytes had on the same level.
	 *
	 * @param level The level of the range, from 0 to 9. If ranges overlap, the lowest level is shown.
	 * @param offset The start offset of the byte range, including the base address.
	 * @param size The number of bytes in the range.
	 * @param color The text color that is used to color that range.
	 * @param bgcolor The background color that is used to color that range.
	 *
	 * @throws IllegalArgumentException Thrown if offset is negative, size is not positive or the level is invalid.
	 */
	public void colorize(final int level, final long offset, final long size, final Color color, final Color bgcolor) {

		if (offset < 0) {
			throw new IllegalArgumentException("Error: Offset can't be negative");
		}

		if (size <= 0) {
			throw new IllegalArgumentException("Error: Size must be positive");
		}

		checkLevel(level);

		m_coloredRanges[level].addRange(new ColoredRange(offset, size, color, bgcolor));

		repaint();
	}

	/**
	 * Stops all timers and removes the listeners of the component, also from its
	 * data provider. Call this method when the component is no longer needed. It
	 * can't be used afterwards.
	 */
	public void dispose() {

		removeMouseListener(m_listener);
		removeMouseMotionListener(m_listener);
		removeMouseWheelListener(m_listener);
		removeFocusListener(m_listener);
		removeComponentListener(m_listener);
		removeKeyListener(m_listener);

		if (m_dataProvider != null) {
			m_dataProvider.removeListener(m_listener);
		}

		m_caret.stop();

		if (m_updateTimer != null) {
			m_updateTimer.stop();
		}
	}

	/**
	 * Starts the timers when the component becomes part of a window.
	 */
	@Override
	public void addNotify() {

		super.addNotify();

		m_caret.start();

		if (m_waitingForData && m_updateTimer != null) {
			m_updateTimer.start();
		}
	}

	/**
	 * Stops the timers when the component is removed from its window or the
	 * window is disposed. Running timers would keep the program alive.
	 */
	@Override
	public void removeNotify() {

		m_caret.stop();

		if (m_updateTimer != null) {
			m_updateTimer.stop();
		}

		super.removeNotify();
	}

	/**
	 * Determines which view the user works in. The user can change it with the
	 * mouse or the Tab key. Listeners are notified about that, even if the offset
	 * stays the same.
	 *
	 * @return True, if the ASCII view is active. False, if the hex view is active.
	 */
	public boolean isAsciiViewActive() {
		return m_activeView == Views.ASCII_VIEW;
	}

	/**
	 * Determines whether the caret is between the two digits of the byte at
	 * {@link #getCurrentOffset()}. If nothing is selected, the next typed digit
	 * replaces the second digit of the byte then.
	 *
	 * @return True, if the caret is at the second digit. False, if it is at the
	 * first digit or if the ASCII view is active.
	 */
	public boolean isCaretAtSecondDigit() {
		return m_activeView == Views.HEX_VIEW && getCurrentNibble() % 2 != 0;
	}

	/**
	 * Determines whether typed bytes are inserted.
	 *
	 * @return True, if the insert mode is on. False, if typed bytes overwrite the data.
	 */
	public boolean isInsertMode() {
		return m_insertMode;
	}

	/**
	 * Returns a flag that indicates whether the bytes inside a column
	 * are flipped or not.
	 *
	 * @return True, if the bytes are flipped. False, otherwise.
	 */
	public boolean isFlipBytes() {
		return m_flipBytes;
	}

	/**
	 * Returns the currently used address mode.
	 *
	 * @return The currently used address mode.
	 */
	public AddressMode getAddressMode() {
		return m_addressMode;
	}

	/**
	 * Returns the current background color of the ASCII view.
	 *
	 * @return The current background color of the ASCII view.
	 */
	public Color getBackgroundColorAsciiView() {
		return m_bgColorAscii;
	}

	/**
	 * Returns the current background color of the hex view.
	 *
	 * @return The current background color of the hex view.
	 */
	public Color getBackgroundColorHexView() {
		return m_bgColorHex;
	}

	/**
	 * Returns the current background color of the offset view.
	 *
	 * @return The current background color of the offset view.
	 */
	public Color getBackgroundColorOffsetView() {
		return m_bgColorOffset;
	}

	/**
	 * Returns the current base address.
	 *
	 * @return The current base address.
	 */
	public long getBaseAddress() {
		return m_baseAddress;
	}

	/**
	 * Returns the number of bytes displayed per column.
	 *
	 * @return The number of bytes displayed per column.
	 */
	public int getBytesPerColumn() {
		return m_bytesPerColumn;
	}

	/**
	 * Returns the current number of bytes displayed per row.
	 *
	 * @return The current number of bytes displayed per row.
	 */
	public int getBytesPerRow() {
		return m_bytesPerRow;
	}

	/**
	 * Returns the color of the caret.
	 *
	 * @return The color of the caret.
	 */
	public Color getCaretColor() {
		return m_caretColor;
	}

	/**
	 * Returns the spacing between columns in pixels.
	 *
	 * @return The spacing between columns.
	 */
	public int getColumnSpacing() {
		return m_columnSpacing;
	}

	/**
	 * Returns the offset at the current caret position.
	 *
	 * @return The offset at the current caret position.
	 */
	public long getCurrentOffset() {

		final long position = getCurrentNibble() / 2;

		// Only the hex view flips bytes.
		return m_baseAddress + (m_activeView == Views.HEX_VIEW ? flipPosition(position) : position);
	}

	/**
	 * Returns the currently used data provider.
	 *
	 * @return The currently used data provider.
	 */
	public IDataProvider getData() {
		return m_dataProvider;
	}

	/**
	 * Returns the current definition status.
	 *
	 * @return The current definition status.
	 */
	public DefinitionStatus getDefinitionStatus() {
		return m_status;
	}

	/**
	 * Returns the offset of the first selected byte.
	 *
	 * @return The offset of the first selected byte or the offset of the caret
	 * if nothing is selected.
	 */
	public long getFirstSelectedOffset() {
		return m_selectionLength == 0 ? getCurrentOffset() : m_baseAddress + getSelectedRange()[0];
	}

	/**
	 * Returns the first visible offset.
	 *
	 * @return The first visible offset.
	 */
	public long getFirstVisibleOffset() {
		return getBaseAddress() + getFirstVisibleByte();
	}

	/**
	 * Returns the current font color of the ASCII view.
	 *
	 * @return The current font color of the ASCII view.
	 */
	public Color getFontColorAsciiView() {
		return m_fontColorAscii;
	}

	/**
	 * Returns the text color of a disabled view.
	 *
	 * @return The text color of a disabled view.
	 */
	public Color getFontColorDisabled() {
		return m_disabledColor;
	}

	/**
	 * Returns the current font color of even columns in the hex view.
	 *
	 * @return The current font color of even columns in the hex view.
	 */
	public Color getFontColorHexView1() {
		return m_fontColorHex1;
	}

	/**
	 * Returns the current font color of odd columns in the hex view.
	 *
	 * @return The current font color of odd columns in the hex view.
	 */
	public Color getFontColorHexView2() {
		return m_fontColorHex2;
	}

	/**
	 * Returns the current font color of the offset view.
	 *
	 * @return The current font color of the offset view.
	 */
	public Color getFontColorOffsetView() {
		return m_fontColorOffsets;
	}
	/**
	 * Returns the text color of selected bytes.
	 *
	 * @return The text color or null if selected bytes use their normal color.
	 */
	public Color getFontColorSelection() {
		return m_fontColorSelection;
	}


	/**
	 * Returns the size of the font that is used to draw all data.
	 *
	 * @return The size of the font that is used to draw all data.
	 */
	public int getFontSize() {
		return m_font.getSize();
	}

	/**
	 * Returns the background color of the byte under the mouse.
	 *
	 * @return The background color of the byte under the mouse.
	 */
	public Color getHighlightColor() {
		return m_colorHighlight;
	}

	/**
	 * Returns the current width of the hex view.
	 *
	 * @return The current width of the hex view.
	 */
	public int getHexViewWidth() {
		return m_hexViewWidth;
	}

	/**
	 * Returns the offset after the last byte of the data.
	 *
	 * @return The offset after the last byte of the data or the base address if there is no data.
	 */
	public long getLastOffset() {
		return getBaseAddress() + (m_dataProvider == null ? 0 : m_dataProvider.getDataLength());
	}

	/**
	 * Returns the number of selected bytes. A byte also counts if only one of
	 * its two hex digits is selected.
	 *
	 * @return The number of selected bytes.
	 */
	public long getSelectedByteCount() {

		if (m_selectionLength == 0) {
			return 0;
		}

		final long first = Math.min(m_selectionStart, getCurrentNibble()) / 2;
		final long last = (Math.max(m_selectionStart, getCurrentNibble()) - 1) / 2;

		return last - first + 1;
	}

	/**
	 * Returns a copy of the selected bytes in the order of their offsets.
	 *
	 * If the bytes are flipped, the user can select bytes in the hex view that
	 * are not next to each other in the data. The bytes between them are not
	 * returned.
	 *
	 * @return The selected bytes. The array is empty if nothing is selected.
	 *
	 * @throws IllegalStateException Thrown if the selection is too large for an array
	 * or if the data is not available.
	 */
	public byte[] getSelectedBytes() {

		if (m_dataProvider == null || m_selectionLength == 0) {
			return new byte[0];
		}

		final long[] range = getSelectedRange();
		final long size = range[1] - range[0] + 1;

		if (size > Integer.MAX_VALUE - 8) {
			throw new IllegalStateException("Error: The selection is too large");
		}

		if (!m_dataProvider.hasData(range[0], (int) size)) {
			throw new IllegalStateException("Error: The selected data is not available");
		}

		final byte[] data = m_dataProvider.getData(range[0], (int) size);

		final byte[] selected = new byte[(int) getSelectedByteCount()];

		if (selected.length == size) {
			System.arraycopy(data, 0, selected, 0, selected.length);
			return selected;
		}

		int count = 0;

		for (int i = 0; i < size; i++) {
			// The ASCII view shows every byte at its real offset.
			if (isSelectedOffset(m_baseAddress + range[0] + i, Views.ASCII_VIEW)) {
				selected[count++] = data[i];
			}
		}

		return selected;
	}

	/**
	 * Returns the length of the selection in hex digits. It is negative if the
	 * selection ends before the position where it was started.
	 */
	long getSelectionLength() {
		return m_selectionLength;
	}

	/**
	 * Returns the preferred size. By default, all columns and 20 rows fit into it.
	 *
	 * @return The preferred size.
	 */
	@Override
	public Dimension getPreferredSize() {

		if (isPreferredSizeSet()) {
			return super.getPreferredSize();
		}

		final int asciiViewWidth = m_paddingAsciiLeft + m_bytesPerRow * m_charWidth + m_paddingAsciiLeft;
		final int width = m_offsetViewWidth + m_hexViewWidth + asciiViewWidth + m_scrollbar.getPreferredSize().width;
		final int height = m_paddingTop + PREFERRED_ROWS * m_rowHeight + m_horizontalScrollbar.getPreferredSize().height;

		return new Dimension(width, height);
	}

	/**
	 * Returns the end of the selection that stays where it is when the selection
	 * is extended. The caret is at the other end.
	 *
	 * @return The offset of the first selected byte or, if the caret is before the
	 * selected bytes, the offset after the last one. If nothing is selected, it is
	 * the offset of the caret.
	 */
	public long getSelectionAnchor() {
		return m_selectionLength < 0 ? m_baseAddress + getSelectedRange()[1] + 1 : getFirstSelectedOffset();
	}

	/**
	 * Returns the background color of selected bytes.
	 *
	 * @return The background color of selected bytes.
	 */
	public Color getSelectionColor() {
		return m_selectionColor;
	}

	/**
	 * Returns the color of the lines between the views.
	 *
	 * @return The color of the lines between the views.
	 */
	public Color getSeparatorColor() {
		return m_separatorColor;
	}

	/**
	 * Returns the number of bytes that are currently visible.
	 *
	 * @return The number of visible bytes.
	 */
	public int getVisibleBytes() {
		return m_dataProvider == null ? 0 : getBytesToDraw();
	}

	/**
	 * Moves the caret to a given offset, scrolls to it and clears the selection.
	 *
	 * @param offset The offset to scroll to.
	 *
	 * @throws IllegalArgumentException Thrown if the offset is out of bounds.
	 */
	public void gotoOffset(final long offset) {

		if (m_dataProvider == null) {
			throw new IllegalStateException("Error: No data provider active");
		}

		if (getCurrentOffset() == offset) {

			if (getSelectionLength() != 0) {
				moveCaret(getCurrentNibble());
				return;
			}

			if (!isPositionVisible(getSelectionStart())) {
				scrollToPosition(getSelectionStart());
			}

			scrollToCaretColumn();

			return;
		}

		final long realOffset = offset - m_baseAddress;

		if (realOffset < 0 || realOffset >= m_dataProvider.getDataLength()) {
			throw new IllegalArgumentException("Error: Invalid offset");
		}

		moveCaret(getCaretPosition(offset));
	}

	/**
	 * Returns the status of the component.
	 *
	 * @return True, if the component is enabled. False, otherwise.
	 */
	@Override
	public boolean isEnabled() {
		return m_enabled;
	}

	/**
	 * Removes an event listener.
	 *
	 * @param listener The listener to remove.
	 *
	 * @throws NullPointerException Thrown if the listener argument is null.
	 * @throws IllegalArgumentException Thrown if the listener was not added before.
	 */
	public void removeHexListener(final IHexViewListener listener) {

		if (listener == null) {
			throw new NullPointerException("Internal Error: Listener can't be null");
		}

		if (!m_listeners.remove(listener)) {
			throw new IllegalArgumentException("Internal Error: Listener was not listening on object");
		}
	}

	/**
	 * Sets the currently used address mode.
	 *
	 * @param mode The new address mode.
	 *
	 * @throws NullPointerException Thrown if the new address mode is null.
	 */
	public void setAddressMode(final AddressMode mode) {

		if (mode == null) {
			throw new NullPointerException("Error: Address mode can't be null");
		}

		m_addressMode = mode;

		updateOffsetViewWidth();
		revalidate();
		setScrollBarMaximum();

		repaint();
	}

	/**
	 * Sets the current background color of the ASCII view.
	 *
	 * @param color The new background color of the ASCII view.
	 *
	 * @throws NullPointerException Thrown if the new color is null.
	 */
	public void setBackgroundColorAsciiView(final Color color) {

		if (color == null) {
			throw new NullPointerException("Error: Color can't be null");
		}

		m_bgColorAscii = color;

		repaint();
	}

	/**
	 * Sets the current background color of the hex view.
	 *
	 * @param color The new background color of the hex view.
	 *
	 * @throws NullPointerException Thrown if the new color is null.
	 */
	public void setBackgroundColorHexView(final Color color) {

		if (color == null) {
			throw new NullPointerException("Error: Color can't be null");
		}

		m_bgColorHex = color;

		repaint();
	}

	/**
	 * Sets the current background color of the offset view.
	 *
	 * @param color The new background color of the offset view.
	 *
	 * @throws NullPointerException Thrown if the new color is null.
	 */
	public void setBackgroundColorOffsetView(final Color color) {

		if (color == null) {
			throw new NullPointerException("Error: Color can't be null");
		}

		m_bgColorOffset = color;

		repaint();
	}

	/**
	 * Sets the offset of the first byte. Data providers do not need to know it.
	 *
	 * @param baseAddress The new base address.
	 *
	 * @throws IllegalArgumentException Thrown if the new base address is negative.
	 */
	public void setBaseAddress(final long baseAddress) {

		checkBaseAddress(baseAddress);

		if (baseAddress == m_baseAddress) {
			return;
		}

		this.m_baseAddress = baseAddress;

		setScrollBarMaximum();

		notifySelectionChanged();

		repaint();
	}

	/**
	 * Sets the number of bytes displayed per column.
	 *
	 * @param bytes The new number of bytes per column.
	 *
	 * @throws IllegalArgumentException Thrown if the new number of bytes is smaller than 1 or bigger than the number of bytes per row.
	 */
	public void setBytesPerColumn(final int bytes) {

		if (bytes <= 0) {
			throw new IllegalArgumentException("Error: Number of bytes must be positive");
		}

		if (bytes > m_bytesPerRow) {
			throw new IllegalArgumentException("Error: Number of bytes can't be more than the number of bytes per row");
		}

		m_bytesPerColumn = bytes;

		updateHexViewWidth();
		revalidate();
		setScrollBarMaximum();

		if (m_flipBytes) {
			notifyColumnsChanged();
		}

		repaint();
	}

	/**
	 * Sets the current number of bytes displayed per row.
	 *
	 * @param value The new number of bytes displayed per row.
	 *
	 * @throws IllegalArgumentException Thrown if the new number is smaller than 1.
	 */
	public void setBytesPerRow(final int value) {

		if (value <= 0) {
			throw new IllegalArgumentException("Error: Value must be positive");
		}

		final long firstVisibleByte = getFirstVisibleByte();
		final boolean caretVisible = isPositionVisible(getCurrentNibble());

		m_bytesPerRow = value;

		updateHexViewWidth();
		revalidate();
		setScrollBarMaximum();

		// Keep showing the same data.
		scrollToRow(firstVisibleByte / m_bytesPerRow);

		if (caretVisible) {
			scrollToCaret();
		}

		if (m_flipBytes) {
			notifyColumnsChanged();
		}

		repaint();
	}

	/**
	 * Sets the color of the caret.
	 *
	 * @param color The new color.
	 *
	 * @throws NullPointerException Thrown if the color is null.
	 */
	public void setCaretColor(final Color color) {

		if (color == null) {
			throw new NullPointerException("Error: Color can't be null");
		}

		m_caretColor = color;

		repaint();
	}

	/**
	 * Sets the rule that is used to color individual bytes. Ranges that were
	 * colored with colorize() take precedence.
	 *
	 * @param colormap The new rule. If this parameter is null, no rule is used.
	 */
	public void setColormap(final IColormap colormap) {
		m_colormap = colormap;

		repaint();
	}

	/**
	 * Sets the spacing between columns.
	 *
	 * @param spacing The spacing between columns in pixels.
	 *
	 * @throws IllegalArgumentException Thrown if the new spacing is smaller than 1.
	 */
	public void setColumnSpacing(final int spacing) {

		if (spacing <= 0) {
			throw new IllegalArgumentException("Error: Spacing must be positive");
		}

		m_columnSpacing = spacing;

		updateHexViewWidth();
		revalidate();
		setScrollBarMaximum();

		repaint();
	}

	/**
	 * Sets the caret to a new offset and clears the selection.
	 *
	 * @param offset The new offset.
	 */
	public void setCurrentOffset(final long offset) {

		if (m_dataProvider == null) {
			return;
		}

		if (offset < getBaseAddress() || offset > getBaseAddress() + m_dataProvider.getDataLength()) {
			throw new IllegalArgumentException("Error: Invalid offset");
		}

		moveCaret(getCaretPosition(offset));
	}

	/**
	 * Shows the bytes of an array. Edits change the array. The base address stays
	 * the same.
	 *
	 * @param data The data to show.
	 *
	 * @throws NullPointerException Thrown if the data is null.
	 */
	public void setData(final byte[] data) {
		setData(new SimpleDataProvider(data));
	}

	/**
	 * Shows the bytes of an array. Edits change the array.
	 *
	 * @param data The data to show.
	 * @param baseAddress The offset of the first byte.
	 *
	 * @throws NullPointerException Thrown if the data is null.
	 * @throws IllegalArgumentException Thrown if the base address is negative.
	 */
	public void setData(final byte[] data, final long baseAddress) {

		final IDataProvider provider = new SimpleDataProvider(data);

		checkBaseAddress(baseAddress);

		// Listeners are only notified about the new data.
		m_baseAddress = baseAddress;
		setData(provider);
	}

	/**
	 * Sets the current data provider.
	 *
	 * The caret moves to the start of the data and the selection is cleared.
	 *
	 * @param data The new data provider or null to show nothing.
	 */
	public void setData(final IDataProvider data) {

		/**
		 * Remove the data listener from the old data source.
		 */
		if (m_dataProvider != null) {
			m_dataProvider.removeListener(m_listener);
		}

		m_dataProvider = data;

		if (m_waitingForData) {
			// The new data has nothing to do with the missing data.
			showAvailableData();
		}

		/**
		 * Add a data listener to the new data source so that the
		 * component can be updated when the data changes.
		 */
		if (data != null) {
			m_dataProvider.addListener(m_listener);
		}

		// Listeners can scroll, so the scroll range must be correct before they are notified.
		setScrollBarMaximum();

		moveCaret(0);
	}

	/**
	 * Changes the definition status of the JHexView component.
	 * This flag determines whether real data or ?? are
	 * displayed.
	 *
	 * @param status The new definition status.
	 *
	 * @throws NullPointerException Thrown if the new definition status is null.
	 */
	public void setDefinitionStatus(final DefinitionStatus status) {

		if (status == null) {
			throw new NullPointerException("Error: Definition status can't be null");
		}

		stopWaitingForData();

		m_status = status;

		repaint();
	}

	/**
	 * Ends the state that was entered because data was missing.
	 */
	private void stopWaitingForData() {

		m_waitingForData = false;

		if (m_updateTimer != null) {
			m_updateTimer.stop();
		}
	}

	/**
	 * Shows real data again after the component waited for missing data.
	 */
	private void showAvailableData() {
		setDefinitionStatus(DefinitionStatus.DEFINED);
	}

	/**
	 * Enables or disables the component.
	 *
	 * @param enabled True to enable the component, false to disable it.
	 */
	@Override
	public void setEnabled(final boolean enabled) {

		if (enabled == m_enabled) {
			return;
		}

		this.m_enabled = enabled;
		//		m_scrollbar.setEnabled(enabled);
		repaint();
	}

	/**
	 * Sets whether the bytes inside each column of the hex view are shown in
	 * reverse order. This is useful for little-endian data. The ASCII view does
	 * not change.
	 *
	 * @param flip True, to flip the bytes. False, otherwise.
	 */
	public void setFlipBytes(final boolean flip) {

		if (m_flipBytes == flip) {
			return;
		}

		m_flipBytes = flip;

		notifyColumnsChanged();

		repaint();
	}

	/**
	 * Sets the current font color of the ASCII view.
	 *
	 * @param color The new font color of the ASCII view.
	 *
	 * @throws NullPointerException Thrown if the new color is null.
	 */
	public void setFontColorAsciiView(final Color color) {

		if (color == null) {
			throw new NullPointerException("Error: Color can't be null");
		}

		m_fontColorAscii = color;

		repaint();
	}

	/**
	 * Sets the text color of a disabled view. It is also used while data is missing.
	 * On a background with the same color, the text is white.
	 *
	 * @param color The new color.
	 *
	 * @throws NullPointerException Thrown if the color is null.
	 */
	public void setFontColorDisabled(final Color color) {

		if (color == null) {
			throw new NullPointerException("Error: Color can't be null");
		}

		m_disabledColor = color;

		repaint();
	}

	/**
	 * Sets the current font color of even columns in the hex view.
	 *
	 * @param color The new font color of even columns in the hex view.
	 *
	 * @throws NullPointerException Thrown if the new color is null.
	 */
	public void setFontColorHexView1(final Color color) {

		if (color == null) {
			throw new NullPointerException("Error: Color can't be null");
		}

		m_fontColorHex1 = color;

		repaint();
	}

	/**
	 * Sets the current font color of odd columns in the hex view.
	 *
	 * @param color The new font color of odd columns in the hex view.
	 *
	 * @throws NullPointerException Thrown if the new color is null.
	 */
	public void setFontColorHexView2(final Color color) {

		if (color == null) {
			throw new NullPointerException("Error: Color can't be null");
		}

		m_fontColorHex2 = color;

		repaint();
	}

	/**
	 * Sets the current font color of the offset view.
	 *
	 * @param color The new font color of the offset view.
	 *
	 * @throws NullPointerException Thrown if the new color is null.
	 */
	public void setFontColorOffsetView(final Color color) {

		if (color == null) {
			throw new NullPointerException("Error: Color can't be null");
		}

		m_fontColorOffsets = color;

		repaint();
	}
	/**
	 * Sets the text color of selected bytes.
	 *
	 * By default, selected bytes keep the text colors of ranges and rules, unless
	 * these also set a background color. The text might not be readable on the
	 * selection then, so these bytes are shown in the text color of the view.
	 *
	 * @param color The new color of all selected bytes or null to use the default.
	 */
	public void setFontColorSelection(final Color color) {

		m_fontColorSelection = color;

		repaint();
	}


	/**
	 * Sets the font that is used to draw all data. Fonts whose characters all have
	 * the same width look best. The width of the hex view is calculated again.
	 *
	 * @param font The new font.
	 *
	 * @throws NullPointerException Thrown if the font is null.
	 */
	@Override
	public void setFont(final Font font) {

		if (font == null) {
			throw new NullPointerException("Error: Font can't be null");
		}

		final boolean caretVisible = isPositionVisible(getCurrentNibble());

		m_font = font;
		super.setFont(font);

		calculateSizes();

		updateOffsetViewWidth();
		updateHexViewWidth();
		revalidate();
		setScrollBarMaximum();

		if (caretVisible) {
			scrollToCaret();
		}

		repaint();
	}

	/**
	 * Sets the size of the font that is used to draw all data. The width of the
	 * hex view is calculated again.
	 *
	 * @param size The size of the font that is used to draw all data.
	 *
	 * @throws IllegalArgumentException Thrown if the new font size is smaller than 1.
	 */
	public void setFontSize(final int size) {

		if (size <= 0) {
			throw new IllegalArgumentException("Error: Font size must be positive");
		}

		setFont(m_font.deriveFont((float) size));
	}


	/**
	 * Sets the background color of the byte under the mouse. Use a transparent
	 * color to turn the highlight off.
	 *
	 * @param color The new color.
	 *
	 * @throws NullPointerException Thrown if the color is null.
	 */
	public void setHighlightColor(final Color color) {

		if (color == null) {
			throw new NullPointerException("Error: Color can't be null");
		}

		m_colorHighlight = color;

		repaint();
	}

	/**
	 * Sets the width of the hex view.
	 *
	 * @param width The new width of the hex view in pixels.
	 *
	 * @throws IllegalArgumentException Thrown if the new width is smaller than 1.
	 */
	public void setHexViewWidth(final int width) {

		if (width <= 0) {
			throw new IllegalArgumentException("Error: Width must be positive");
		}

		m_hexViewWidth = width;

		revalidate();
		setScrollBarMaximum();

		repaint();
	}

	/**
	 * Sets whether typed bytes are inserted instead of overwriting the data. The
	 * insert mode also turns on the Delete and Backspace keys. By default, it is off.
	 *
	 * It has no effect if the data provider does not support it, see
	 * {@link IDataProvider#isResizable()}. Colored ranges keep their offsets if
	 * bytes are inserted or deleted.
	 *
	 * @param insert True, to insert typed bytes. False, to overwrite the data.
	 */
	public void setInsertMode(final boolean insert) {
		m_insertMode = insert;
	}

	/**
	 * Sets the menu creator of the hex view control.
	 *
	 * @param creator The new menu creator. If this parameter is null, no context menu is shown in the component.
	 */
	public void setMenuCreator(final IMenuCreator creator) {
		m_menuCreator = creator;
	}

	/**
	 * Sets the background color of selected bytes.
	 *
	 * @param color The new selection color.
	 *
	 * @throws NullPointerException Thrown if the color is null.
	 */
	public void setSelectionColor(final Color color) {

		if (color == null) {
			throw new NullPointerException("Error: Color can't be null");
		}

		m_selectionColor = color;

		repaint();
	}
	/**
	 * Sets the color of the lines between the views.
	 *
	 * @param color The new color.
	 *
	 * @throws NullPointerException Thrown if the color is null.
	 */
	public void setSeparatorColor(final Color color) {

		if (color == null) {
			throw new NullPointerException("Error: Color can't be null");
		}

		m_separatorColor = color;

		repaint();
	}


	/**
	 * Selects bytes and scrolls to the first one if it is not visible. The caret
	 * moves behind the last selected byte.
	 *
	 * If the bytes are flipped, the hex view can only select bytes that it shows
	 * next to each other. For other bytes, the ASCII view becomes active.
	 *
	 * @param offset The offset of the first byte, including the base address.
	 * @param byteCount The number of bytes. If it is 0, only the caret is moved.
	 *
	 * @throws IllegalStateException Thrown if there is no data provider.
	 * @throws IllegalArgumentException Thrown if the bytes are not inside the data.
	 */
	public void setSelection(final long offset, final long byteCount) {

		if (m_dataProvider == null) {
			throw new IllegalStateException("Error: No data provider active");
		}

		final long first = offset - m_baseAddress;

		if (first < 0 || first > m_dataProvider.getDataLength()) {
			throw new IllegalArgumentException("Error: Invalid offset");
		}

		if (byteCount < 0 || byteCount > m_dataProvider.getDataLength() - first) {
			throw new IllegalArgumentException("Error: Invalid number of bytes");
		}

		if (byteCount == 0) {
			moveCaret(getCaretPosition(offset));
			return;
		}

		final long start = prepareSelection(first, byteCount);

		m_selectionLength = 2 * byteCount;
		setCurrentPosition(2 * start);
		scrollToCaretColumn();

		repaint();
	}

	/**
	 * Selects the bytes between two offsets and scrolls to the caret if it is not
	 * visible. Unlike {@link #setSelection(long, long)}, this method can put the
	 * caret before the selected bytes.
	 *
	 * To extend the selection, pass {@link #getSelectionAnchor()} as the first
	 * offset. If the bytes are flipped, the ASCII view can become active like in
	 * {@link #setSelection(long, long)}.
	 *
	 * @param anchor The offset where the selection starts, including the base address.
	 * @param caret The offset where the selection ends and the caret is put. The
	 * byte at the higher one of the two offsets is not selected. If both are the
	 * same, only the caret is moved.
	 *
	 * @throws IllegalStateException Thrown if there is no data provider.
	 * @throws IllegalArgumentException Thrown if one of the offsets is neither inside
	 * the data nor directly behind it.
	 */
	public void setSelectionEnds(final long anchor, final long caret) {

		if (m_dataProvider == null) {
			throw new IllegalStateException("Error: No data provider active");
		}

		final long first = Math.min(anchor, caret) - m_baseAddress;
		final long byteCount = Math.max(anchor, caret) - m_baseAddress - first;

		if (Math.min(anchor, caret) < m_baseAddress || byteCount > m_dataProvider.getDataLength() - first) {
			throw new IllegalArgumentException("Error: Invalid offset");
		}

		if (byteCount == 0) {
			moveCaret(getCaretPosition(caret));
			return;
		}

		final long start = prepareSelection(first, byteCount);

		m_selectionStart = 2 * (caret > anchor ? start : start + byteCount);
		setSelectionLength(caret > anchor ? 2 * byteCount : -2 * byteCount);
		scrollToCaret();
	}

	/**
	 * Finds the place where bytes are shown next to each other. If there is none
	 * in the hex view, the ASCII view becomes active.
	 *
	 * @param first The position of the first byte in the data.
	 * @param byteCount The number of bytes.
	 *
	 * @return The position of the first byte in the active view.
	 */
	private long prepareSelection(final long first, final long byteCount) {

		if (m_activeView == Views.HEX_VIEW) {

			final long[] flipped = flipRange(first, first + byteCount - 1);

			if (flipped[1] - flipped[0] == byteCount - 1) {
				return flipped[0];
			}

			m_activeView = Views.ASCII_VIEW;
		}

		return first;
	}

	/**
	 * Changes the length of the selection.
	 *
	 * @param selectionLength The new length in hex digits. It is negative if the
	 * selection ends before its start.
	 */
	void setSelectionLength(final long selectionLength) {

		m_selectionLength = selectionLength;

		notifySelectionChanged();

		repaint();
	}

	/**
	 * Removes special colorization from a range of bytes on level 0.
	 *
	 * @param offset The start offset of the byte range, including the base address.
	 * @param size The number of bytes in the byte range.
	 *
	 * @throws IllegalArgumentException Thrown if offset is negative or size is not positive.
	 */
	public void uncolorize(final long offset, final long size) {
		uncolorize(0, offset, size);
	}

	/**
	 * Removes special colorization from a range of bytes.
	 *
	 * @param level The level to remove the colors from, from 0 to 9. Other levels do not change.
	 * @param offset The start offset of the byte range, including the base address.
	 * @param size The number of bytes in the byte range.
	 *
	 * @throws IllegalArgumentException Thrown if offset is negative, size is not positive or the level is invalid.
	 */
	public void uncolorize(final int level, final long offset, final long size) {

		if (offset < 0) {
			throw new IllegalArgumentException("Error: Offset can't be negative");
		}

		if (size <= 0) {
			throw new IllegalArgumentException("Error: Size must be positive");
		}

		checkLevel(level);

		m_coloredRanges[level].removeRange(offset, size);

		repaint();
	}

	/**
	 * Removes all special range colorizations from all levels.
	 */
	public void uncolorizeAll() {

		for (final ColoredRangeManager coloredRange : m_coloredRanges) {
			coloredRange.clear();
		}

		repaint();
	}

	/**
	 * Removes all special range colorizations from one level.
	 *
	 * @param level The level to clear, from 0 to 9.
	 *
	 * @throws IllegalArgumentException Thrown if the level is invalid.
	 */
	public void uncolorizeAll(final int level) {

		checkLevel(level);

		m_coloredRanges[level].clear();

		repaint();
	}

	/**
	 * Moves the caret to the start or the end of the data.
	 */
	private class DataAction extends AbstractAction {

		private static final long serialVersionUID = 7264415382907134401L;

		private final boolean m_toEnd;

		private DataAction(final boolean toEnd) {
			m_toEnd = toEnd;
		}

		public void actionPerformed(final ActionEvent arg0) {
			if (m_dataProvider != null) {
				moveCaretByKey(arg0, m_toEnd ? getNibbleCount() : 0, false);
			}
		}
	}

	private class DeleteAction extends AbstractAction {

		private static final long serialVersionUID = 4410365264935417212L;

		/**
		 * True, to delete the byte before the caret.
		 */
		private final boolean m_backwards;

		private DeleteAction(final boolean backwards) {
			m_backwards = backwards;
		}

		public void actionPerformed(final ActionEvent arg0) {

			if (!canResizeData()) {
				return;
			}

			long position = getFirstSelectedOffset() - m_baseAddress;

			if (m_selectionLength != 0) {

				if (checkEditPosition(position)) {
					deleteSelection();
					finishResizing(position, 0);
				}

				return;
			}

			// Behind the first digit, backspace deletes the byte that is being typed.
			if (m_backwards && !isCaretAtSecondDigit()) {
				position--;
			}

			if (position >= 0 && position < m_dataProvider.getDataLength() && checkEditPosition(position)) {
				m_dataProvider.deleteData(position, 1);
				finishResizing(position, 0);
			}
		}

		/**
		 * Leaves the key to the program if nothing can be deleted.
		 */
		@Override
		public boolean isEnabled() {
			return canResizeData();
		}
	}

	private class DownAction extends AbstractAction {

		private static final long serialVersionUID = -6501310447863685486L;

		public void actionPerformed(final ActionEvent arg0) {
			changeBy(arg0, 2 * m_bytesPerRow);
		}
	}

	/**
	 * Event listeners are moved into an internal class to avoid publishing
	 * the listener methods in the public interface of the JHexView.
	 *
	 * @author sp
	 *
	 */
	private class InternalListener implements AdjustmentListener, MouseListener, MouseMotionListener, FocusListener, IDataChangedListener, ComponentListener, KeyListener, MouseWheelListener {

		/**
		 * Returns the first selected nibble or the nibble at the caret if
		 * nothing is selected.
		 */
		private long getFirstSelectedNibble() {
			return getSelectionStart() + Math.min(0, getSelectionLength());
		}

		/**
		 * Clears the selection and moves the caret to the nibble that is about
		 * to be edited. Listeners are notified when the caret moves on after
		 * the edit.
		 */
		private void moveCaretForEdit(final long position) {

			m_selectionStart = position;
			m_selectionLength = 0;

			scrollToCaret();
		}

		/**
		 * Determines whether a key was pressed as part of a shortcut and not to
		 * type a character.
		 */
		private boolean isShortcut(final KeyEvent event) {

			if (event.isAltGraphDown()) {
				return false;
			}

			if (event.isMetaDown()) {
				return true;
			}

			if (event.isControlDown() && event.isAltDown()) {
				// This can be AltGr on Windows, which never types plain letters or digits.
				final char c = event.getKeyChar();
				return c < 128 && Character.isLetterOrDigit(c);
			}

			// The Option key of a Mac is used to type characters.
			return event.isControlDown() || event.isAltDown() && !IS_MAC;
		}

		private void keyPressedInAsciiView(final KeyEvent arg0) {

			// Bytes are shown as Latin-1. Other characters do not fit into a byte.
			if (arg0.getKeyChar() > 0xFF) {
				return;
			}

			if (canResizeData()) {

				final long position = getFirstSelectedOffset() - m_baseAddress;

				if (checkEditPosition(position)) {
					deleteSelection();
					m_dataProvider.insertData(position, new byte[] { (byte) arg0.getKeyChar() });
					finishResizing(position + 1, 0);
				}

				return;
			}

			// In the ASCII view only whole bytes can be edited.
			final long pos = getFirstSelectedNibble() / 2 * 2;

			if (pos >= getNibbleCount()) {
				return;
			}

			if (!m_dataProvider.hasData(pos / 2, 1)) {
				// Show the byte so that the missing data is requested.
				moveCaret(pos);
				return;
			}

			moveCaretForEdit(pos);

			// Unlike in the hex view, bytes are never flipped in the ASCII view.
			final byte[] data = m_dataProvider.getData(pos / 2, 1);

			data[0] = (byte) arg0.getKeyChar();

			m_dataProvider.setData(pos / 2, data);

			setSelectionStart(getSelectionStart() + 2);
			scrollToCaret();
		}

		/**
		 * The first digit inserts a new byte, the second digit completes it. If
		 * bytes are flipped, new bytes are still added in the order of the data.
		 */
		private void insertDigit(final int value) {

			final long position = getFirstSelectedOffset() - m_baseAddress;

			if (!checkEditPosition(position)) {
				return;
			}

			if (getSelectionLength() == 0 && isCaretAtSecondDigit()) {

				final byte[] data = m_dataProvider.getData(position, 1);

				data[0] = (byte) (data[0] & 0xF0 | value);

				m_dataProvider.setData(position, data);

				finishResizing(position + 1, 0);
			}
			else {
				deleteSelection();
				m_dataProvider.insertData(position, new byte[] { (byte) (value << 4) });
				finishResizing(position, 1);
			}
		}

		private void keyPressedInHexView(final KeyEvent key) {

			final int value = Character.digit(key.getKeyChar(), 16);

			if (value == -1) {
				return;
			}

			if (canResizeData()) {
				insertDigit(value);
				return;
			}

			final long pos = getFirstSelectedNibble();

			if (pos >= getNibbleCount()) {
				return;
			}

			final long dataPosition = flipPosition(pos / 2);

			if (!m_dataProvider.hasData(dataPosition, 1)) {
				// Show the byte so that the missing data is requested.
				moveCaret(pos);
				return;
			}

			moveCaretForEdit(pos);

			final byte[] data = m_dataProvider.getData(dataPosition, 1);

			if (pos % 2 == 0) {
				data[0] = (byte) (data[0] & 0x0F | value << 4);
			}
			else {
				data[0] = (byte) (data[0] & 0xF0 | value);
			}

			m_dataProvider.setData(dataPosition, data);

			setSelectionStart(getSelectionStart() + 1);
			scrollToCaret();
		}

		public void adjustmentValueChanged(final AdjustmentEvent arg0) {

			if (arg0.getSource() == m_scrollbar) {
				// Nothing to do if the scroll bar was only adjusted to the current row.
				if (arg0.getValue() != m_firstRow / m_rowsPerScrollStep) {
					m_firstRow = Math.min(arg0.getValue() * m_rowsPerScrollStep, m_lastFirstRow);

					checkMissingData();
				}
			}
			else {
				m_firstColumn = arg0.getValue();
			}

			repaint();
		}

		public void componentHidden(final ComponentEvent arg0) {
		}

		public void componentMoved(final ComponentEvent arg0) {
		}

		public void componentResized(final ComponentEvent arg0) {

			setScrollBarMaximum();
			checkMissingData();
		}

		public void componentShown(final ComponentEvent arg0) {
		}

		public void dataChanged() {

			setScrollBarMaximum();
			limitSelection();

			// The size of the last column determines how its bytes are flipped.
			if (m_flipBytes && m_dataProvider != null && m_dataProvider.getDataLength() != m_notifiedDataLength) {
				notifyColumnsChanged();
			}

			checkMissingData();

			repaint();
		}

		public void focusGained(final FocusEvent arg0) {
			m_caret.show();
			repaint();
		}

		public void focusLost(final FocusEvent arg0) {
			repaint();
		}

		public void keyPressed(final KeyEvent arg0) {

			if (!isEnabled() || m_dataProvider == null || isShortcut(arg0)) {
				return;
			}

			if (m_status != DefinitionStatus.DEFINED) {
				// Nobody should change bytes that are only shown as question marks.
				return;
			}

			if (m_activeView == Views.HEX_VIEW) {

				if (m_dataProvider.isEditable()) {
					keyPressedInHexView(arg0);
				}
			}
			else {

				if (m_dataProvider.isEditable() && isPrintableCharacter(arg0.getKeyChar())) {
					keyPressedInAsciiView(arg0);
				}
			}

			repaint();
		}

		public void keyReleased(final KeyEvent arg0) {
		}

		public void keyTyped(final KeyEvent arg0) {
		}

		public void mouseClicked(final MouseEvent arg0) {
		}

		/**
		 * Selects everything from the pressed character to the character under
		 * the mouse. Beside or below the text, the closest character is used.
		 */
		private void dragInAsciiView(final int x, final int y) {

			if (m_dataProvider.getDataLength() == 0) {
				return;
			}

			final int column = (x - getAsciiViewLeft() - m_paddingAsciiLeft) / m_charWidth;
			final int row = (y - (m_paddingTop - m_charHeight)) / m_rowHeight;

			final long character = Math.min(m_dataProvider.getDataLength() - 1,
					getEarlierBytes() + (long) row * m_bytesPerRow + Math.max(0, Math.min(column, m_bytesPerRow - 1)));

			final long length = 2 * character - getSelectionStart();

			if (length == 0 && Math.abs(x - m_dragStartX) < m_charWidth / 2) {
				// The mouse often moves a bit during a click.
				setSelectionLength(0);
			}
			else {
				setSelectionLength(length >= 0 ? length + 2 : length);
			}
		}

		/**
		 * Selects everything from the pressed digit to the digit under the mouse.
		 * Beside or below the digits, the closest end of a row or of the data is used.
		 */
		private void dragInHexView(final int x, final int y) {

			final int xInRow = Math.max(0, x - getHexViewLeft() - m_paddingHexLeft);

			final int column = xInRow / getColumnSize();
			final int digitInColumn = Math.min(xInRow % getColumnSize() / m_charWidth, 2 * m_bytesPerColumn);
			final int digit = Math.min(2 * column * m_bytesPerColumn + digitInColumn, 2 * m_bytesPerRow);
			final int row = (y - (m_paddingTop - m_charHeight)) / m_rowHeight;

			final long position = Math.min(getNibbleCount(),
					2 * (getEarlierBytes() + (long) row * m_bytesPerRow) + digit);

			setSelectionLength(position - getSelectionStart());
		}

		/**
		 * Extends the selection to the clicked place as if the mouse was dragged there.
		 */
		private void extendSelection(final int x, final int y) {

			final boolean hexViewClicked = isInsideHexView(x, y);

			if (m_dataProvider == null || !hexViewClicked && !isInsideAsciiView(x, y)) {
				return;
			}

			final Views clickedView = hexViewClicked ? Views.HEX_VIEW : Views.ASCII_VIEW;

			if (clickedView != m_activeView) {
				m_activeView = clickedView;
				convertSelection();
			}

			// The selection can be extended further by dragging.
			m_dragStartX = x;

			if (hexViewClicked) {
				dragInHexView(x, y);
			}
			else {
				dragInAsciiView(x, y);
			}

			m_caret.show();
		}

		/**
		 * Returns the offset of the byte that was clicked.
		 *
		 * @param position The nibble at the coordinates.
		 */
		private long getOffsetAt(final long position, final int x, final int y) {

			// Only the hex view flips bytes.
			return m_baseAddress + (isInsideHexView(x, y) ? flipPosition(position / 2) : position / 2);
		}

		/**
		 * Determines whether there is a selected byte at the coordinates.
		 */
		private boolean isSelectionAt(final int x, final int y) {

			final long position = getNibbleAtCoordinate(x, y);

			return position != -1 && isSelectedOffset(m_baseAddress + position / 2,
					isInsideHexView(x, y) ? Views.HEX_VIEW : Views.ASCII_VIEW);
		}

		public void mouseDragged(final MouseEvent arg0) {

			// The byte under the mouse is highlighted while dragging, too.
			mouseMoved(arg0);

			// Only select if the mouse was pressed on data with a button that moves the caret.
			if (!isEnabled() || m_dataProvider == null || m_selectionClicked || m_dragStartX == -1) {
				return;
			}

			final int x = arg0.getX();
			final int y = arg0.getY();

			// The first row starts above its baseline.
			final int top = m_paddingTop - m_charHeight;

			if (y < top) {
				scrollToPosition(2L * getFirstVisibleByte() - 2 * m_bytesPerRow);

				// The length is negative if the selection ends before its start.
				setSelectionLength(Math.max(getSelectionLength() - 2 * m_bytesPerRow, -getSelectionStart()));
			}
			else if (y >= top + m_rowHeight * getNumberOfVisibleRows()) {

				scrollToPosition(2L * getFirstVisibleByte() + 2 * m_bytesPerRow);

				// The selection ends at the last byte.
				setSelectionLength(Math.min(getSelectionLength() + 2 * m_bytesPerRow, getNibbleCount() - getSelectionStart()));
			}
			else {
				if (m_activeView == Views.ASCII_VIEW) {
					dragInAsciiView(x, y);
				}
				else {
					dragInHexView(x, y);
				}
			}
		}

		public void mouseEntered(final MouseEvent arg0) {
		}

		public void mouseExited(final MouseEvent arg0) {

			// No row is that far up, so nothing is highlighted.
			m_lastMouseY = Integer.MIN_VALUE;

			repaint();
		}

		public void mouseMoved(final MouseEvent arg0) {

			m_lastMouseX = arg0.getX();
			m_lastMouseY = arg0.getY();

			repaint();
		}

		public void mousePressed(final MouseEvent event) {

			m_dragStartX = -1;

			if (!isEnabled()) {
				return;
			}

			// On a Mac, Ctrl and the left button open context menus, too.
			final boolean menuClicked = event.getButton() == MouseEvent.BUTTON3 || event.isPopupTrigger();

			// Context menus can refer to the selection, so it is kept if it was clicked.
			m_selectionClicked = menuClicked && isSelectionAt(event.getX(), event.getY());

			if (m_selectionClicked) {
				requestFocusInWindow();
			}
			else if (event.isShiftDown() && event.getButton() == MouseEvent.BUTTON1 && !menuClicked) {
				requestFocusInWindow();
				extendSelection(event.getX(), event.getY());
			}
			else if (event.getButton() == MouseEvent.BUTTON1 || menuClicked) {

				// Clear the selection, but keep the caret where it is in case no data was
				// clicked. We don't want the notifiers to kick in here.
				m_selectionStart = getCurrentNibble();
				m_selectionLength = 0;

				requestFocusInWindow();

				final int x = event.getX();
				final int y = event.getY();

				final long position = getNibbleAtCoordinate(x, y);

				m_dragStartX = position != -1 ? x : -1;

				if (position != -1) {

					m_caret.show();
					// Listeners can ask for the current offset, which depends on the active view.
					if (isInsideHexView(x, y)) {
						m_activeView = Views.HEX_VIEW;
					}
					else if (isInsideAsciiView(x, y)) {
						m_activeView = Views.ASCII_VIEW;
					}

					setCurrentPosition(position);

					repaint();
				}
				else {

					// m_selectionLength = 0 must be notified in case the click position is invalid.

					notifySelectionChanged();

					repaint();
				}
			}

			if (menuClicked) {

				final int x = event.getX();
				final int y = event.getY();

				final long position = getNibbleAtCoordinate(x, y);

				if (position != -1) {

					m_caret.show();

					if (m_menuCreator != null) {

						final JPopupMenu menu = m_menuCreator.createMenu(getOffsetAt(position, x, y));

						if (menu != null) {
							menu.show(JHexView.this, x, y);
						}
					}

					repaint();
				}

			}
		}

		public void mouseReleased(final MouseEvent arg0) {
		}

		public void mouseWheelMoved(final MouseWheelEvent e) {

			// Mouse wheel support for scrolling

			if (!isEnabled())
			{
				return;
			}

			// The system determines whether the wheel scrolls lines or pages.
			final boolean pages = e.getScrollType() == MouseWheelEvent.WHEEL_BLOCK_SCROLL;

			if (e.isShiftDown()) {
				// This is also how trackpads report that they were swiped sideways.
				m_horizontalScrollbar.setValue(m_horizontalScrollbar.getValue()
						+ (pages ? e.getWheelRotation() * m_horizontalScrollbar.getBlockIncrement() : e.getUnitsToScroll()));
			}
			else {
				scrollToRow(m_firstRow + (pages ? (long) e.getWheelRotation() * Math.max(1, getNumberOfVisibleRows() - 1)
						: e.getUnitsToScroll()));
			}
		}
	}

	private class LeftAction extends AbstractAction {

		private static final long serialVersionUID = -9032577023548944503L;

		public void actionPerformed(final ActionEvent arg0)
		{
			changeBy(arg0, m_activeView == Views.HEX_VIEW ? -1 : -2);
		}
	}

	private class PageDownAction extends AbstractAction {

		private static final long serialVersionUID = 490837791577654025L;

		public void actionPerformed(final ActionEvent arg0) {
			changeBy(arg0, getNumberOfVisibleRows() * m_bytesPerRow * 2);
		}
	}

	private class PageUpAction extends AbstractAction {

		private static final long serialVersionUID = -7424423002191015929L;

		public void actionPerformed(final ActionEvent arg0) {
			changeBy(arg0, -getNumberOfVisibleRows() * m_bytesPerRow * 2);
		}
	}

	private class RightAction extends AbstractAction {

		private static final long serialVersionUID = 3857972387525998636L;

		public void actionPerformed(final ActionEvent arg0) {
			changeBy(arg0, m_activeView == Views.HEX_VIEW ? 1 : 2);
		}
	}

	/**
	 * Moves the caret to the start or the end of its row.
	 */
	private class RowAction extends AbstractAction {

		private static final long serialVersionUID = -5129463708843318270L;

		private final boolean m_toEnd;

		private RowAction(final boolean toEnd) {
			m_toEnd = toEnd;
		}

		public void actionPerformed(final ActionEvent arg0) {

			if (m_dataProvider == null) {
				return;
			}

			final long rowLength = NIBBLES_PER_BYTE * m_bytesPerRow;
			final long rowStart = getCaretRowNibble() / rowLength * rowLength;

			if (!m_toEnd) {
				moveCaretByKey(arg0, rowStart, false);
				return;
			}

			final long rowEnd = Math.min(rowStart + rowLength, getNibbleCount());
			final boolean complete = rowEnd == rowStart + rowLength;

			if ((arg0.getModifiers() & ActionEvent.SHIFT_MASK) != 0) {
				moveCaretByKey(arg0, rowEnd, complete);
			}
			else {
				// Behind the last byte of a complete row, the caret would be in the next row.
				moveCaretByKey(arg0, complete ? rowEnd - NIBBLES_PER_BYTE : rowEnd, false);
			}
		}
	}

	private class TabAction extends AbstractAction {

		private static final long serialVersionUID = -3265020583339369531L;

		public void actionPerformed(final ActionEvent arg0) {

			// Switch between hex and ASCII view

			m_activeView = m_activeView == Views.HEX_VIEW ? Views.ASCII_VIEW : Views.HEX_VIEW;

			convertSelection();
			scrollToCaretColumn();

			m_caret.show();
			repaint();
		}
	}

	private class UpAction extends AbstractAction {

		private static final long serialVersionUID = -3513103611571283106L;

		public void actionPerformed(final ActionEvent arg0) {
			changeBy(arg0, -2 * m_bytesPerRow);
		}
	}

	/**
	 * Enumeration that is used to decide which view of
	 * the component has the focus.
	 *
	 */
	private enum Views {
		HEX_VIEW, ASCII_VIEW
	}

	private class WaitingForDataAction extends AbstractAction {

		private static final long serialVersionUID = -610823391617272365L;

		public void actionPerformed(final ActionEvent arg0) {

			if (m_dataProvider == null) {
				((Timer) arg0.getSource()).stop();
			}
			else if (hasVisibleData()) {

				showAvailableData();
			}
			else if (!m_dataProvider.keepTrying()) {
				((Timer) arg0.getSource()).stop();
			}
		}

	}

	/**
	 * Enumeration that is used to switch the output format
	 * of the offsets between 32 bit mode and 64 bit mode. The default is AUTO.
	 *
	 */
	public enum AddressMode {
		/** Offsets with 8 digits if all visible offsets fit, otherwise with 16 digits. */
		AUTO,

		/** Offsets with 8 digits. Only the last 8 digits of larger offsets are shown. */
		BIT32,

		/** Offsets with 16 digits. */
		BIT64
	}

	/**
	 * Enumeration that is used to decided whether
	 * real data or ??? is shown.
	 *
	 */
	public enum DefinitionStatus {
		/** The data is shown. */
		DEFINED,

		/** Question marks are shown. */
		UNDEFINED
	}
}
