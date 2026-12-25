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
	void offsetsStartAtZeroByDefault() {
		final byte[] bytes = { 1, 2, 3, 4 };
		final SimpleDataProvider provider = new SimpleDataProvider(bytes);
		assertEquals(0, provider.getOffset());
		assertArrayEquals(bytes, provider.getData(provider.getOffset(), 4));
		assertArrayEquals(new byte[] { 2, 3 }, provider.getData(1, 2));
	}

	@Test
	void offsetsIncludeTheBaseAddress() {
		final byte[] bytes = { 1, 2, 3, 4 };
		final SimpleDataProvider provider = new SimpleDataProvider(bytes, 0x1000);
		assertEquals(0x1000, provider.getOffset());
		assertEquals(4, provider.getDataLength());
		assertArrayEquals(bytes, provider.getData(provider.getOffset(), 4));
		assertArrayEquals(new byte[] { 2, 3 }, provider.getData(0x1001, 2));
		provider.setData(0x1003, new byte[] { 9 });
		assertArrayEquals(new byte[] { 1, 2, 3, 9 }, bytes);
	}

	@Test
	void onlyOffsetsInsideTheDataAreAvailable() {
		final SimpleDataProvider provider = new SimpleDataProvider(new byte[4], 0x1000);
		assertTrue(provider.hasData(0x1000, 4));
		assertFalse(provider.hasData(0, 4));
		assertFalse(provider.hasData(0x1002, 4));
	}

	@Test
	void negativeBaseAddressesAreRejected() {
		assertThrows(IllegalArgumentException.class, () -> new SimpleDataProvider(new byte[4], -1));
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
}
