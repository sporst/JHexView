package tv.porst.jhexview;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Random;

import javax.swing.JScrollBar;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import tv.porst.jhexview.JHexView.DefinitionStatus;

/**
 * Performs random actions and checks the state of the view after each of them.
 * The actions only depend on the number of the run, so failures can be repeated.
 */
class JHexViewStressTest {

	private static final int RUNS = 60;

	private static final int ACTIONS = 150;

	private static final String[] KEYS = { "LEFT", "RIGHT", "UP", "DOWN", "PAGE_UP", "PAGE_DOWN", "TAB", "shift LEFT",
			"shift RIGHT", "shift UP", "shift DOWN", "shift PAGE_UP", "shift PAGE_DOWN", "HOME", "END",
			"ctrl HOME", "ctrl END", "shift HOME", "shift END", "shift ctrl HOME", "shift ctrl END" };

	/** Random data that can change its size and does not have all of its bytes. */
	private static class Provider extends AbstractDataProvider {
		byte[] bytes;
		final boolean complete;

		Provider(final Random random) {
			bytes = new byte[random.nextInt(4) == 0 ? random.nextInt(3) : random.nextInt(5000)];
			random.nextBytes(bytes);
			complete = random.nextInt(3) != 0;
		}

		@Override
		public byte[] getData(final long offset, final int length) {
			assertTrue(offset >= 0 && length > 0 && offset + length <= bytes.length, offset + "+" + length);
			assertTrue(hasData(offset, length), "missing: " + offset + "+" + length);
			return Arrays.copyOfRange(bytes, (int) offset, (int) offset + length);
		}

		@Override
		public long getDataLength() {
			return bytes.length;
		}

		@Override
		public boolean hasData(final long offset, final int length) {
			return complete || offset + length <= bytes.length / 3 || offset >= bytes.length / 2;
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
		public void insertData(final long offset, final byte[] data) {
			assertTrue(offset >= 0 && offset <= bytes.length, "insert at " + offset);
			final byte[] old = bytes;
			bytes = Arrays.copyOf(old, old.length + data.length);
			System.arraycopy(data, 0, bytes, (int) offset, data.length);
			System.arraycopy(old, (int) offset, bytes, (int) offset + data.length, (int) (old.length - offset));
			notifyDataChanged();
		}

		@Override
		public void deleteData(final long offset, final long count) {
			assertTrue(offset >= 0 && count > 0 && offset + count <= bytes.length, "delete " + offset + "+" + count);
			final byte[] old = bytes;
			bytes = Arrays.copyOf(old, (int) (old.length - count));
			System.arraycopy(old, (int) (offset + count), bytes, (int) offset, (int) (old.length - offset - count));
			notifyDataChanged();
		}

		void resize(final int length) {
			bytes = Arrays.copyOf(bytes, length);
			notifyDataChanged();
		}

		@Override
		public void setData(final long offset, final byte[] data) {
			assertTrue(hasData(offset, data.length), "missing: " + offset);
			System.arraycopy(data, 0, bytes, (int) offset, data.length);
			notifyDataChanged();
		}
	}

	private Random random;

	private JHexView view;

	private Provider provider;

	/** What the listener was told: the offset and the number of bytes. */
	private final long[] notified = new long[2];

	private JScrollBar scrollBar(final int orientation) {
		return Arrays.stream(view.getComponents()).map(component -> (JScrollBar) component)
				.filter(bar -> bar.getOrientation() == orientation).findFirst().get();
	}

	private MouseEvent mouse(final int id, final int button) {
		return new MouseEvent(view, id, 0, random.nextInt(3) == 0 ? InputEvent.SHIFT_DOWN_MASK : 0, random.nextInt(900) - 50, random.nextInt(600) - 50, 1, false, button);
	}

	private void type() {
		final char c = random.nextBoolean() ? "0123456789abcdefABCDEF".charAt(random.nextInt(22))
				: (char) (32 + random.nextInt(220));
		final byte[] before = provider == null ? new byte[0] : provider.bytes.clone();
		final long selected = view.getSelectedByteCount();
		view.getKeyListeners()[0].keyPressed(new KeyEvent(view, KeyEvent.KEY_PRESSED, 0, 0, 0, c));
		if (provider != null && provider.bytes.length != before.length) {
			assertTrue(view.isInsertMode());
			assertEquals(before.length - selected + 1, provider.bytes.length);
			assertEquals(0, view.getSelectedByteCount());
			return;
		}
		if (view.isInsertMode() && selected > 0) {
			return; // One selected byte was replaced.
		}
		int changed = 0;
		for (int i = 0; i < before.length; i++) {
			changed += before[i] == provider.bytes[i] ? 0 : 1;
		}
		assertTrue(changed <= 1, "changed bytes: " + changed);
	}

	private void delete() {
		final int length = provider == null ? 0 : provider.bytes.length;
		final long selected = view.getSelectedByteCount();
		final String key = random.nextBoolean() ? "DELETE" : "BACK_SPACE";
		view.getActionMap().get(key).actionPerformed(new ActionEvent(view, 0, key));
		if (provider != null && provider.bytes.length != length) {
			assertTrue(view.isInsertMode());
			assertEquals(length - Math.max(1, selected), provider.bytes.length);
			assertEquals(0, view.getSelectedByteCount());
		}
	}

	private void select() {
		final int first = random.nextInt(provider.bytes.length + 1);
		final int count = random.nextInt(provider.bytes.length - first + 1);
		final long start = view.getBaseAddress() + first;
		if (random.nextBoolean()) {
			view.setSelection(start, count);
		}
		else {
			view.setSelectionEnds(start + count, start);
			assertEquals(start + count, view.getSelectionAnchor());
		}
		assertEquals(count, view.getSelectedByteCount());
		if (count > 0) {
			assertEquals(view.getBaseAddress() + first, view.getFirstSelectedOffset());
			if (provider.complete) {
				assertArrayEquals(Arrays.copyOfRange(provider.bytes, first, first + count), view.getSelectedBytes());
			}
		}
	}

	private void act(final int action) {
		switch (action) {
		case 0:
			provider = new Provider(random);
			view.setData(provider);
			break;
		case 1:
			view.setSize(random.nextInt(900), random.nextInt(500));
			view.doLayout();
			view.getComponentListeners()[0].componentResized(null);
			break;
		case 2:
			view.setFontSize(1 + random.nextInt(40));
			break;
		case 3:
			view.setBytesPerRow(1 + random.nextInt(40));
			break;
		case 4:
			view.setBytesPerColumn(1 + random.nextInt(view.getBytesPerRow()));
			break;
		case 5:
			view.setFlipBytes(random.nextBoolean());
			break;
		case 6:
			view.setBaseAddress(random.nextLong() >>> 1 + random.nextInt(62));
			break;
		case 7:
			view.getMouseListeners()[0].mousePressed(mouse(MouseEvent.MOUSE_PRESSED, 1 + random.nextInt(3)));
			break;
		case 8:
			view.getMouseMotionListeners()[0].mouseDragged(mouse(MouseEvent.MOUSE_DRAGGED, MouseEvent.BUTTON1));
			break;
		case 9:
			view.getMouseWheelListeners()[0].mouseWheelMoved(new MouseWheelEvent(view, 0, 0, 0, 0, 0, 0, false,
					MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, random.nextInt(41) - 20));
			break;
		case 10:
			scrollBar(JScrollBar.VERTICAL).setValue(random.nextInt(500));
			scrollBar(JScrollBar.HORIZONTAL).setValue(random.nextInt(100));
			break;
		case 11:
			if (provider != null) {
				provider.resize(random.nextInt(5000));
			}
			break;
		case 12:
			if (provider != null) {
				select();
			}
			break;
		case 13:
			view.setDefinitionStatus(random.nextInt(4) == 0 ? DefinitionStatus.UNDEFINED : DefinitionStatus.DEFINED);
			break;
		case 14:
			if (random.nextInt(4) == 0) {
				provider = null;
				view.clearData();
			}
			break;
		case 15:
		case 16:
			type();
			break;
		case 17:
			view.setInsertMode(random.nextBoolean());
			delete();
			break;
		default:
			final String key = KEYS[random.nextInt(KEYS.length)];
			view.getActionMap().get(key).actionPerformed(
					new ActionEvent(view, 0, key, key.startsWith("shift") ? ActionEvent.SHIFT_MASK : 0));
			break;
		}
	}

	private void check() {
		final long length = provider == null ? 0 : provider.bytes.length;
		final long caret = view.getCurrentOffset() - view.getBaseAddress();
		assertTrue(caret >= 0 && caret <= length, "caret: " + caret + " of " + length);
		assertTrue(view.getSelectedByteCount() <= length);
		assertTrue(view.getVisibleBytes() >= 0);
		assertTrue(caret < length || !view.isCaretAtSecondDigit(), "second digit behind the data");
		assertTrue(view.getFirstVisibleOffset() >= view.getBaseAddress());
		assertEquals(notified[0], view.getFirstSelectedOffset());
		assertEquals(notified[1], view.getSelectedByteCount());
		if (provider != null && provider.complete) {
			assertEquals(view.getSelectedByteCount(), view.getSelectedBytes().length);
		}
		if (view.getWidth() > 0 && view.getHeight() > 0 && random.nextInt(4) == 0) {
			view.paint(new BufferedImage(view.getWidth(), view.getHeight(), BufferedImage.TYPE_INT_RGB).getGraphics());
		}
	}

	private void run(final int run) {
		random = new Random(run);
		provider = null;
		Arrays.fill(notified, 0);
		view = new JHexView();
		view.setSize(800, 300);
		view.doLayout();
		view.addHexListener((offset, byteCount) -> {
			notified[0] = offset;
			notified[1] = byteCount;
		});
		for (int i = 0; i < ACTIONS; i++) {
			final int action = random.nextInt(21);
			try {
				act(action);
				check();
			}
			catch (final RuntimeException | AssertionError e) {
				throw new AssertionError("run " + run + ", action " + i + " (" + action + "): " + e, e);
			}
		}
		view.dispose();
	}

	@Test
	void randomActionsKeepTheViewConsistent() throws Exception {
		final Throwable[] error = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				for (int run = 0; run < RUNS; run++) {
					run(run);
				}
			}
			catch (final Throwable t) {
				error[0] = t;
			}
		});
		if (error[0] != null) {
			throw new AssertionError(error[0]);
		}
	}
}
