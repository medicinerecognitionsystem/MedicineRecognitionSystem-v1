import PhotosUI
import SwiftUI

/// The single screen of the app: aim, capture, read. There is no home screen;
/// opening the app puts you in the viewfinder.
struct ScannerView: View {
    @ObservedObject var scanner: ScannerModel
    @StateObject private var camera = CameraController()
    @StateObject private var speaker = Speaker()
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.openURL) private var openURL

    @State private var isPickingPhoto = false
    @State private var pickedPhoto: PhotosPickerItem?

    private var isBusy: Bool { scanner.state == .scanning }

    private var result: ScanResult? {
        if case .done(let result) = scanner.state { return result }
        return nil
    }

    private var problem: CameraController.Problem? {
        if case .unavailable(let problem) = camera.status { return problem }
        return nil
    }

    var body: some View {
        VStack(spacing: 16) {
            Wordmark()
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 20)
                .padding(.top, 8)

            preview
                .overlay(alignment: .bottom) { messageBanner }
                // Edge to edge with square corners, like the system camera.
                .clipped()

            controls
                .frame(height: 84)
                .padding(.bottom, 12)
        }
        .background { Palette.sky.ignoresSafeArea() }
        // By item, so the sheet keeps its content while it slides away.
        .sheet(item: shownResult) {
            ResultSheet(
                result: $0,
                photo: scanner.scannedPhoto,
                speaker: speaker,
                onScanAgain: scanner.scanAgain
            )
        }
        .photosPicker(isPresented: $isPickingPhoto, selection: $pickedPhoto, matching: .images)
        .onChange(of: pickedPhoto) { _, item in
            guard let item else { return }
            pickedPhoto = nil
            Task {
                await scanner.scan {
                    guard let data = try await item.loadTransferable(type: Data.self) else {
                        throw ScannerModel.UnreadablePhoto()
                    }
                    return data
                }
            }
        }
        .onChange(of: scenePhase, initial: true) { _, phase in
            switch phase {
            case .active: Task { await camera.start() }
            case .background:
                camera.stop()
                speaker.stop()
            default: break
            }
        }
        .onChange(of: result) { _, new in
            if let new { speaker.speak(new.spokenSentences) } else { speaker.stop() }
        }
        .sensoryFeedback(.success, trigger: result) { _, new in new != nil }
        .sensoryFeedback(.error, trigger: scanner.message) { _, new in new != nil }
        // The white is the identity.
        .preferredColorScheme(.light)
    }

    private var shownResult: Binding<ScanResult?> {
        Binding(
            get: { result },
            set: { if $0 == nil { scanner.scanAgain() } }
        )
    }

    @ViewBuilder private var preview: some View {
        if let problem {
            noCamera(problem)
        } else {
            CameraPreview(session: camera.session)
                .background(.black)
                .overlay { ViewfinderFrame(isBusy: isBusy) }
        }
    }

    @ViewBuilder private var controls: some View {
        if problem != nil && !isBusy {
            PrimaryButton(title: "Choose a photo", symbol: "photo.on.rectangle") {
                isPickingPhoto = true
            }
            .padding(.horizontal, 16)
        } else {
            CaptureBar(
                canCapture: camera.status == .ready,
                isBusy: isBusy,
                isTorchOn: camera.isTorchOn,
                hasTorch: camera.hasTorch,
                onCapture: { Task { await scanner.scan(camera.takePhoto) } },
                onPickPhoto: { isPickingPhoto = true },
                onToggleTorch: camera.toggleTorch
            )
        }
    }

    private func noCamera(_ problem: CameraController.Problem) -> some View {
        VStack(spacing: 20) {
            Image(systemName: "camera.fill")
                .font(.system(size: 42))
                .foregroundStyle(Palette.sun)
                .frame(width: 112, height: 112)
                .background(.white, in: Circle())
                .accessibilityHidden(true)
            Text(problem.title)
                .font(.screenTitle)
                .foregroundStyle(Palette.ink)
            if problem == .permission {
                Button("Open Settings") {
                    if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                }
                .font(.action)
                .buttonStyle(.bordered)
                .buttonBorderShape(.capsule)
                .controlSize(.large)
                .tint(Palette.dusk)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Palette.haze)
    }

    @ViewBuilder private var messageBanner: some View {
        if let message = scanner.message {
            Text(message)
                .font(.message)
                .foregroundStyle(Palette.ink)
                .padding(.horizontal, 20)
                .padding(.vertical, 14)
                .background(.regularMaterial, in: Capsule())
                .padding(20)
                .onTapGesture { scanner.message = nil }
                .task(id: message) {
                    AccessibilityNotification.Announcement(message).post()
                    try? await Task.sleep(for: .seconds(4))
                    if !Task.isCancelled { scanner.message = nil }
                }
        }
    }
}
