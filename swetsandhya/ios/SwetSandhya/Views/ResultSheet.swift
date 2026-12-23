import SwiftUI

/// What was found, in a standard sheet that can be swiped away.
struct ResultSheet: View {
    let result: ScanResult
    /// Kept as state so it stays put while the sheet slides away.
    @State var photo: UIImage?
    let speaker: Speaker
    let onScanAgain: () -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 28) {
                ForEach(Array(result.medicines.enumerated()), id: \.offset) { index, medicine in
                    if index > 0 { Divider() }
                    MedicineDetails(medicine: medicine, isFirst: index == 0, photo: photo) {
                        SpeechButton(speaker: speaker, sentences: result.spokenSentences)
                    }
                }
            }
            .padding(.horizontal, 24)
            .padding(.top, 36)
            .padding(.bottom, 12)
        }
        .scrollBounceBehavior(.basedOnSize)
        .safeAreaInset(edge: .bottom) {
            PrimaryButton(title: "Scan another", symbol: "viewfinder", action: onScanAgain)
                .padding(.horizontal, 24)
                .padding(.vertical, 12)
                .background(.white)
        }
        .foregroundStyle(Palette.ink)
        .presentationDetents([.fraction(0.62), .large])
        .presentationDragIndicator(.visible)
        .presentationBackground(.white)
    }
}

/// Only the first medicine gets the photo, the loud name and the speech button,
/// which covers them all.
private struct MedicineDetails: View {
    let medicine: Medicine
    let isFirst: Bool
    let photo: UIImage?
    @ViewBuilder let speechButton: () -> SpeechButton

    var body: some View {
        VStack(alignment: .leading, spacing: 20) {
            HStack(spacing: 16) {
                // The photo beside the name: is this the box in your hand?
                if isFirst, let photo {
                    Image(uiImage: photo)
                        .resizable()
                        .scaledToFill()
                        .frame(width: 64, height: 64)
                        .clipShape(RoundedRectangle(
                            cornerRadius: Palette.radiusMedium, style: .continuous
                        ))
                        .accessibilityLabel("Your photo")
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(medicine.genericName)
                        .font(isFirst ? .medicineName : .screenTitle)
                        // One line for one word, so it shrinks instead of breaking.
                        .lineLimit(medicine.genericName.contains(" ") ? 3 : 1)
                        .minimumScaleFactor(0.6)
                        .accessibilityAddTraits(.isHeader)
                    if medicine.hasPurpose {
                        Text(medicine.purposeText).foregroundStyle(Palette.inkMuted)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                // Its circle ends where the warning block ends.
                if isFirst { speechButton() }
            }

            if medicine.hasWarning {
                VStack(alignment: .leading, spacing: 8) {
                    Label {
                        Text(medicine.warningTitle).foregroundStyle(Palette.onGlow)
                    } icon: {
                        Image(systemName: "exclamationmark.triangle.fill")
                            .foregroundStyle(Palette.dusk)
                    }
                    .font(.sectionTitle)
                    Text(medicine.warningText).lineSpacing(3)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(20)
                .background(
                    Palette.glow,
                    in: RoundedRectangle(cornerRadius: Palette.radiusLarge, style: .continuous)
                )
            }

            if !medicine.hasPurpose && !medicine.hasWarning {
                Text("No label details").foregroundStyle(Palette.inkMuted)
            }
        }
    }
}

/// Shows whether the result is being read out, and changes it.
private struct SpeechButton: View {
    @ObservedObject var speaker: Speaker
    let sentences: [String]

    var body: some View {
        Button {
            if speaker.isSpeaking { speaker.stop() } else { speaker.speak(sentences) }
        } label: {
            Image(systemName: speaker.isSpeaking ? "speaker.wave.2.fill" : "speaker.slash.fill")
                .font(.system(size: 18, weight: .semibold))
                .foregroundStyle(Palette.dusk)
                .frame(width: 48, height: 48)
                .background(Palette.haze, in: Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(speaker.isSpeaking ? "Stop reading aloud" : "Read aloud")
    }
}
