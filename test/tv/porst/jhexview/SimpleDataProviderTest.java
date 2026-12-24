package tv.porst.jhexview;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SimpleDataProviderTest {

	@Test
	void offsetsStartAtZeroByDefault() {
		final byte[] bytes = { 1, 2, 3, 4 };
		final SimpleDataProvider provider = new SimpleDataProvider(bytes);
		assertEquals(0, provider.getOffset());
		assertArrayEquals(bytes, provider.getData());
		assertArrayEquals(new byte[] { 2, 3 }, provider.getData(1, 2));
	}

	@Test
	void offsetsIncludeTheBaseAddress() {
		final byte[] bytes = { 1, 2, 3, 4 };
		final SimpleDataProvider provider = new SimpleDataProvider(bytes, 0x1000);
		assertEquals(0x1000, provider.getOffset());
		assertEquals(4, provider.getDataLength());
		assertArrayEquals(bytes, provider.getData());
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
}
