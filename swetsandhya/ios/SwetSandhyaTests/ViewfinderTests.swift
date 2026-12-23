import XCTest
@testable import SwetSandhya

final class ViewfinderTests: XCTestCase {
    func testWindowIsCentredInThePreviewAndWiderThanTall() {
        let screens = [
            CGSize(width: 390, height: 844),
            CGSize(width: 844, height: 390),
            CGSize(width: 800, height: 1280),
        ]
        for screen in screens {
            let window = ViewfinderFrame.window(in: screen)

            XCTAssertTrue(CGRect(origin: .zero, size: screen).contains(window), "\(screen)")
            XCTAssertGreaterThan(window.width, window.height)
            XCTAssertEqual(window.midY, screen.height / 2, accuracy: 0.01)
        }
    }

    func testWindowSpansAPortraitPhoneBetweenTheInsets() {
        let window = ViewfinderFrame.window(in: CGSize(width: 390, height: 844))

        XCTAssertEqual(window.width, 342, accuracy: 0.01)
    }
}
