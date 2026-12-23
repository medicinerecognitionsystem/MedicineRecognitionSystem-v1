import XCTest
@testable import SwetSandhya

@MainActor
final class ScannerModelTests: XCTestCase {
    private let jpeg = Data([0xFF, 0xD8, 0xFF])
    private let result = ScanResult(
        medicines: [Medicine(genericName: "Ibuprofen", purpose: "Pain", warning: "Ulcers")]
    )

    func testAScanShowsItsResultAndScanAgainClearsIt() async {
        let expected = result
        let model = ScannerModel(identify: { _ in expected })

        await model.scan { self.jpeg }
        XCTAssertEqual(model.state, .done(expected))

        model.scanAgain()
        XCTAssertEqual(model.state, .idle)
    }

    func testFailuresReturnToIdleWithAMessage() async {
        let model = ScannerModel(identify: { _ in throw ScanError(message: "No luck") })

        await model.scan { self.jpeg }
        XCTAssertEqual(model.message, "No luck")
        XCTAssertEqual(model.state, .idle)

        await model.scan { Data("not an image".utf8) }
        XCTAssertEqual(model.message, "Couldn't open that photo")

        await model.scan { throw CameraController.CaptureError() }
        XCTAssertEqual(model.message, "Couldn't take the photo")
        XCTAssertEqual(model.state, .idle)
    }
}
