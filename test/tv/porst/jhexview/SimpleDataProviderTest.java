package tv.porst.jhexview;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class SimpleDataProviderTest {

	@Test
	void offsetsStartAtZero() {
		final byte[] bytes = { 1, 2, 3, 4 };
		final SimpleDataProvider provider = new SimpleDataProvider(bytes);
		assertEquals(4, provider.getDataLength());
		assertArrayEquals(bytes, provider.getData(0, 4));
		assertArrayEquals(new byte[] { 2, 3 }, provider.getData(1, 2));
		provider.setData(3, new byte[] { 9 });
		assertArrayEquals(new byte[] { 1, 2, 3, 9 }, bytes);
	}

	@Test
	void onlyOffsetsInsideTheDataAreAvailable() {
		final SimpleDataProvider provider = new SimpleDataProvider(new byte[4]);
		assertTrue(provider.hasData(0, 4));
		assertFalse(provider.hasData(-1, 4));
		assertFalse(provider.hasData(2, 4));
	}

	@Test
	void listenersAreNotifiedAboutChanges() {
		final byte[] bytes = new byte[4];
		final SimpleDataProvider provider = new SimpleDataProvider(bytes);
		final List<Byte> seen = new ArrayList<Byte>();
		final IDataChangedListener listener = () -> seen.add(bytes[1]);
		provider.addListener(listener);
		provider.addListener(listener);
		provider.setData(1, new byte[] { 5 });
		assertEquals(Arrays.asList((byte) 5), seen);

		assertThrows(IndexOutOfBoundsException.class, () -> provider.setData(4, new byte[] { 6 }));
		assertEquals(1, seen.size());

		provider.removeListener(listener);
		provider.setData(1, new byte[] { 7 });
		assertEquals(1, seen.size());
	}

	@Test
	void offsetsOutsideTheDataAreRejected() {
		final byte[] bytes = new byte[4];
		final SimpleDataProvider provider = new SimpleDataProvider(bytes);
		for (final long offset : new long[] { -1, 4, 1L << 32, Long.MAX_VALUE }) {
			assertFalse(provider.hasData(offset, 1));
			assertThrows(IndexOutOfBoundsException.class, () -> provider.getData(offset, 1));
			assertThrows(IndexOutOfBoundsException.class, () -> provider.setData(offset, new byte[] { 9 }));
		}
		assertArrayEquals(new byte[4], bytes);
	}
}
