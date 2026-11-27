package com.snapmaps.app;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.assertEquals;

/** OCR geometry fixtures. These test address selection, not OCR recognition or device capture. */
public final class AddressExtractorTest {
    private static AddressExtractor.Line line(String text, int y, int height) {
        return new AddressExtractor.Line(text, 30, y, 650, y + height);
    }
    private static AddressExtractor.Line footer() { return line("Complete Ride", 680, 28); }
    private static String extract(AddressExtractor.Line... lines) {
        return AddressExtractor.extract(Arrays.asList(lines), 720, 800);
    }

    @Test public void bottomCardWinsOverMapLabelsAndPassengerName() {
        assertEquals("Brigade Cornerstone Utopia, Paradise, Brigade Cornerstone Utopia, Bengaluru, Karnataka, India",
                extract(line("HSR LAYOUT", 20, 24), line("Bommasandra", 330, 24),
                        line("Rider Name", 520, 29),
                        line("Brigade Cornerstone Utopia, Paradise, Brigade", 560, 24),
                        line("Cornerstone Utopia, Bengaluru, Karnataka, India", 600, 24), footer()));
    }

    @Test public void longAddressKeepsWordsAcrossVisualWraps() {
        assertEquals("AJ Power Solutions, 4th Main Road, Muneswara Layout, NGEF Layout, Sadanandanagar, Bennigana Halli, Bengaluru, Karnataka, India",
                extract(line("HSR LAYOUT", 300, 24), line("Md", 480, 29),
                        line("AJ Power Solutions, 4th Main Road, Muneswara", 520, 24),
                        line("Layout, NGEF Layout, Sadanandanagar, Bennigana", 560, 24),
                        line("Halli, Bengaluru, Karnataka, India", 600, 24), footer()));
    }

    @Test public void ocrBlockOrderDoesNotChangeTheDestination() {
        List<AddressExtractor.Line> lines = new ArrayList<>(Arrays.asList(
                line("Rider", 520, 29), line("Example Apartments, 4th Main Road,", 560, 24),
                line("Bengaluru, Karnataka, India", 600, 24), footer()));
        String expected = AddressExtractor.extract(lines, 720, 800);
        Collections.reverse(lines);
        assertEquals("Example Apartments, 4th Main Road, Bengaluru, Karnataka, India", expected);
        assertEquals(expected, AddressExtractor.extract(lines, 720, 800));
    }

    @Test public void mapOnlyScreenshotDoesNotBecomeAnAddress() {
        assertEquals("", extract(line("Marathahalli", 300, 24), line("HSR Layout", 590, 24)));
    }

    @Test public void footerAloneDoesNotPullInDistantMapLabels() {
        assertEquals("", extract(line("HSR Layout", 200, 24), footer()));
    }

    @Test public void unrelatedMessageDoesNotBecomeADestination() {
        assertEquals("", extract(line("Customer", 520, 29), line("Please call when you arrive", 560, 24), footer()));
    }

    @Test public void placeNameIsKeptWhenWrappedWithoutPassengerHeader() {
        assertEquals("Brigade Cornerstone Utopia Bengaluru, Karnataka, India",
                extract(line("Brigade Cornerstone Utopia", 560, 24),
                        line("Bengaluru, Karnataka, India", 600, 24), footer()));
    }

    @Test public void rightHandMapLabelIsExcluded() {
        assertEquals("Example Apartments, 4th Main Road, Bengaluru, Karnataka, India",
                extract(line("Example Apartments, 4th Main Road,", 560, 24),
                        line("Bengaluru, Karnataka, India", 600, 24),
                        new AddressExtractor.Line("Other Layout", 440, 640, 700, 664), footer()));
    }

    @Test public void bottomMultilineAddressCanWorkWithoutRideButton() {
        assertEquals("Example Apartments, 4th Main Road, Bengaluru, Karnataka, India",
                extract(line("Example Apartments, 4th Main Road,", 660, 24),
                        line("Bengaluru, Karnataka, India", 700, 24)));
    }

    @Test public void kannadaCombiningMarksRemainInTheAddress() {
        assertEquals("ಉದಾಹರಣೆ ಅಪಾರ್ಟ್ಮೆಂಟ್, ನಾಲ್ಕನೇ ಮುಖ್ಯ ರಸ್ತೆ, ಬೆಂಗಳೂರು, ಕರ್ನಾಟಕ, ಭಾರತ",
                extract(line("ಉದಾಹರಣೆ ಅಪಾರ್ಟ್ಮೆಂಟ್, ನಾಲ್ಕನೇ ಮುಖ್ಯ ರಸ್ತೆ,", 560, 24),
                        line("ಬೆಂಗಳೂರು, ಕರ್ನಾಟಕ, ಭಾರತ", 600, 24), footer()));
    }

    @Test public void parcelReachedCardPreservesBatteryLandmarkFromReportedLayout() {
        // Manually transcribed OCR geometry from the reference, not an OCR/device test.
        assertEquals("Azzu Enterprises, Immadihalli Main Road, beside amaron battery and meat and eat, Vinayaka Layout, Whitefield, Bengaluru, Karnataka, India",
                extract(line("Nexus Whitefield", 90, 24), line("Rider Name", 480, 29),
                        line("Azzu Enterprises, Immadihalli Main Road, beside", 520, 24),
                        line("amaron battery and meat and eat, Vinayaka Layout,", 560, 24),
                        line("Whitefield, Bengaluru, Karnataka, India", 600, 24),
                        new AddressExtractor.Line("Reached", 297, 680, 430, 710)));
    }

    @Test public void allSupportedRideFootersBoundTheAddress() {
        for (String footer : Arrays.asList("Start Ride", "Reached", "Complete Ride", "End Ride", "Finish Ride")) {
            assertEquals(footer, "Example Apartments, 4th Main Road, Bengaluru, Karnataka, India",
                    extract(line("Example Apartments, 4th Main Road,", 560, 24),
                            line("Bengaluru, Karnataka, India", 600, 24),
                            line(footer, 650, 28), line("Unrelated Road, Bengaluru", 700, 24)));
        }
    }

    @Test public void batteryBusinessLineIsNotDiscardedOnCompleteRideScreen() {
        assertEquals("Example Battery Centre, Main Road, Bengaluru, Karnataka, India",
                extract(line("Example Battery Centre, Main Road,", 560, 24),
                        line("Bengaluru, Karnataka, India", 600, 24), footer()));
    }

    @Test public void googleDoddanekundiAddressKeepsSpecificPlaceName() {
        assertEquals("Google Bengaluru, Doddanekundi, Bengaluru, Karnataka, India",
                extract(line("Rider Name", 520, 29), line("Google Bengaluru, Doddanekundi,", 560, 24),
                        line("Bengaluru, Karnataka, India", 600, 24), footer()));
    }

    @Test public void addressWithControlWordsIsPreserved() {
        assertEquals("Near Drop Location Cafe, Main Road, Bengaluru, Karnataka, India",
                extract(line("Near Drop Location Cafe, Main Road,", 560, 24),
                        line("Bengaluru, Karnataka, India", 600, 24), footer()));
    }

    @Test public void reachedInBusinessNameIsNotTreatedAsFooter() {
        assertEquals("Reached Apartments, Main Road, Bengaluru, Karnataka, India",
                extract(line("Reached Apartments, Main Road,", 560, 24),
                        line("Bengaluru, Karnataka, India", 600, 24), footer()));
    }

    @Test public void standaloneMapControlsStillDoNotPolluteAddress() {
        assertEquals("Example Apartments, Main Road, Bengaluru, Karnataka, India",
                extract(line("Go to Drop Parcel", 440, 24), line("Google", 480, 24),
                        line("Battery: 58%", 520, 24), line("Example Apartments, Main Road,", 560, 24),
                        line("Bengaluru, Karnataka, India", 600, 24), footer()));
    }

    @Test public void starCaptainBannerDoesNotBecomePartOfAddress() {
        assertEquals("Sri venkateshwara luxury Pg for ladies, Reliance digital and the hub, Sarjapur - Marathahalli Road, Ambalipura, Bellandur, Bengaluru, Karnataka, Republic of India",
                extract(line("Star Captain", 300, 24), line("You got this order because you are a", 350, 24),
                        line("Star Captain", 390, 24), line("Rider Name", 480, 29),
                        line("Sri venkateshwara luxury Pg for ladies, Reliance digital", 520, 24),
                        line("and the hub, Sarjapur - Marathahalli Road, Ambalipura,", 560, 24),
                        line("Bellandur, Bengaluru, Karnataka, Republic of India", 600, 24), footer()));
    }

    @Test public void sameSizeOneWordLandmarkIsNotDeletedAsPassengerName() {
        assertEquals("Paradise Bengaluru, Karnataka, India",
                extract(line("Paradise", 560, 24), line("Bengaluru, Karnataka, India", 600, 24), footer()));
    }
    @Test public void standaloneHouseNumberIsPreservedWithConnectedStreetAddress() {
        assertEquals("47-48 HAL 3rd Stage, Bhoomi Reddy Colony, Bengaluru, Karnataka, India",
                extract(line("Rider Name", 480, 29), line("47-48", 520, 24),
                        line("HAL 3rd Stage, Bhoomi Reddy Colony,", 560, 24),
                        line("Bengaluru, Karnataka, India", 600, 24), footer()));
    }
    @Test public void tallerPgHeadingIsNotDeletedAsPassengerName() {
        assertEquals("Example Luxury PG Main Road, Bengaluru, Karnataka, India",
                extract(line("Example Luxury PG", 560, 28), line("Main Road, Bengaluru, Karnataka, India", 600, 24), footer()));
    }
}
