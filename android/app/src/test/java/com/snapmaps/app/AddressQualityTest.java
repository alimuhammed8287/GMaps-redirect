package com.snapmaps.app;

import org.junit.Test;
import static org.junit.Assert.*;

public final class AddressQualityTest {
    @Test public void cityOnlyReadingNeedsReview() {
        assertFalse(AddressQuality.reviewReason("Bengaluru, Karnataka, Republic of India, 560103").isEmpty());
    }
    @Test public void shortCompanyAndLocalityNeedsReview() {
        assertFalse(AddressQuality.reviewReason("Google Bengaluru, Doddanekundi, Karnataka, India").isEmpty());
    }
    @Test public void missingOrTruncatedTextNeedsReview() {
        assertFalse(AddressQuality.reviewReason("Example Road...").isEmpty());
        assertFalse(AddressQuality.reviewReason("Example \ufffd Road").isEmpty());
    }
    @Test public void fullSpecificAddressDoesNotNeedExtraTextReview() {
        assertEquals("", AddressQuality.reviewReason("Azzu Enterprises, Immadihalli Main Road, Vinayaka Layout, Whitefield, Bengaluru"));
    }
}
