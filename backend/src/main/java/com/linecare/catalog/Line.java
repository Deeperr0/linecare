package com.linecare.catalog;

/** The invented factory's lines. The page has the same list in catalog.json. */
public enum Line {
	FILLING_1, PACKING_1, PACKING_2;

	/** The line that the demo simulator drives. */
	public static final Line DEMO = FILLING_1;
}
