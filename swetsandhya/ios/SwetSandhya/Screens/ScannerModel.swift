import SwiftUI

/// The scan itself: photo in, medicines or a message out. Whether the camera is
/// usable is separate, so a failed library scan returns to whatever the camera
/// was already showing.
@MainActor
final class ScannerModel: ObservableObject {
    enum State: Equatable {
        case idle
        case scanning
        case done(ScanResult)
    }

    /// Reading the chosen photo failed.
    struct UnreadablePhoto: Error {}

    @Published private(set) var state: State = .idle
    /// The photo behind the current result.
    @Published private(set) var scannedPhoto: UIImage?
    @Published var message: String?

    private let identify: (Photo) async throws -> ScanResult

    init(identify: @escaping (Photo) async throws -> ScanResult) {
        self.identify = identify
    }

    convenience init(api: MedicineAPI) {
        self.init(identify: { try await api.identify($0) })
    }

    /// Scans the data `read` provides. Ignored while another scan is running.
    func scan(_ read: () async throws -> Data) async {
        guard state != .scanning else { return }
        state = .scanning
        message = nil

        do {
            let data = try await read()
            // Converting a large HEIC takes long enough to stall the screen.
            let photo = await Task.detached { Photo(data: data) }.value
            guard let photo else { throw UnreadablePhoto() }
            let result = try await identify(photo)
            scannedPhoto = await UIImage(data: photo.data)?.byPreparingForDisplay()
            state = .done(result)
            return
        } catch let error as ScanError {
            message = error.message
        } catch is CameraController.CaptureError {
            message = "Couldn't take the photo"
        } catch is CancellationError {
            // Nothing to report.
        } catch {
            message = "Couldn't open that photo"
        }
        reset()
    }

    func scanAgain() {
        if case .done = state { reset() }
    }

    private func reset() {
        state = .idle
        scannedPhoto = nil
    }
}
