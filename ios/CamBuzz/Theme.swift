import SwiftUI

extension Color {
    init(hex: UInt32) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255,
            opacity: 1
        )
    }

    /// A color that follows the light and dark appearance.
    static func adaptive(_ light: UInt32, _ dark: UInt32) -> Color {
        Color(UIColor { trait in
            let hex = trait.userInterfaceStyle == .dark ? dark : light
            return UIColor(
                red: CGFloat((hex >> 16) & 0xFF) / 255,
                green: CGFloat((hex >> 8) & 0xFF) / 255,
                blue: CGFloat(hex & 0xFF) / 255,
                alpha: 1
            )
        })
    }
}

/// CamBuzz palette. Same cream, yellow and ink colors as the web and Android apps.
enum CB {
    static let bg = Color.adaptive(0xFBFAF6, 0x14120F)
    static let surface = Color.adaptive(0xFFFFFF, 0x1E1C18)
    static let surfaceVariant = Color.adaptive(0xF3F1EA, 0x2A2823)
    static let surfaceContainer = Color.adaptive(0xF6F4EE, 0x1A1815)
    static let ink = Color.adaptive(0x1F1E1A, 0xF5F2E9)
    static let muted = Color.adaptive(0x615F58, 0xB9B5AA)
    static let border = Color.adaptive(0xE4E2DA, 0x3B3830)
    static let outline = Color.adaptive(0xD6D3CB, 0x4A473E)
    static let yellow = Color(hex: 0xFFD549)
    static let yellowSoft = Color(hex: 0xFFE272)
    static let inkFixed = Color(hex: 0x1F1E1A)
    static let purple = Color.adaptive(0xFF654194, 0xFFCDB8F5)
    static let error = Color.adaptive(0xFFAB3218, 0xFFFFB4AB)
    static let primaryContainer = Color.adaptive(0xFFFFE272, 0xFF4A4020)
    static let onPrimaryContainer = Color.adaptive(0xFF1F1E1A, 0xFFFFE9A0)
    static let noticeBg = Color.adaptive(0xFFFFF3C2, 0xFF3A3520)
    static let noticeFg = Color.adaptive(0xFF1F1E1A, 0xFFFFE9A0)
    static let errorBg = Color.adaptive(0xFFFFE7E2, 0xFF4A1F17)
    static let errorFg = Color.adaptive(0xFF972715, 0xFFFFB4AB)
    static let cardShape = Color.adaptive(0xFFFFFF, 0x1F1D19)
}

extension Font {
    static func cb(_ size: CGFloat, _ weight: Font.Weight = .regular) -> Font {
        .system(size: size, weight: weight)
    }
}

// MARK: - Buttons

struct PrimaryButton: View {
    let title: String
    var loading: Bool = false
    var fullWidth: Bool = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if loading {
                    ProgressView().tint(CB.surface).scaleEffect(0.75)
                }
                Text(title)
                    .font(.cb(15, .bold))
                    .lineLimit(1)
            }
            .foregroundStyle(CB.surface)
            .padding(.horizontal, 20)
            .padding(.vertical, 12)
            .frame(maxWidth: fullWidth ? .infinity : nil)
            .background(CB.ink, in: Capsule())
        }
        .buttonStyle(.plain)
        .disabled(loading)
        .opacity(loading ? 0.65 : 1)
    }
}

struct SoftButton: View {
    let title: String
    var selected: Bool = false
    var fullWidth: Bool = false
    var enabled: Bool = true
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.cb(15, .bold))
                .lineLimit(1)
                .foregroundStyle(CB.ink)
                .padding(.horizontal, 20)
                .padding(.vertical, 12)
                .frame(maxWidth: fullWidth ? .infinity : nil)
                .background(selected ? CB.primaryContainer : CB.surfaceVariant, in: Capsule())
                .overlay(Capsule().stroke(selected ? CB.yellow : Color.clear, lineWidth: 1))
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .opacity(enabled ? 1 : 0.5)
    }
}

struct Chip: View {
    let title: String
    var selected: Bool = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.cb(14, .semibold))
                .lineLimit(1)
                .foregroundStyle(selected ? CB.onPrimaryContainer : CB.muted)
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .background(selected ? CB.primaryContainer : CB.surfaceVariant, in: Capsule())
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Cards and labels

struct Card<Content: View>: View {
    var action: (() -> Void)? = nil
    @ViewBuilder var content: () -> Content

    var body: some View {
        Group {
            if let action {
                Button(action: action) { content() }
                    .buttonStyle(.plain)
            } else {
                content()
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(CB.cardShape, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).stroke(CB.border, lineWidth: 1))
    }
}

struct SectionHeading: View {
    let title: String
    var actionTitle: String? = nil
    var action: (() -> Void)? = nil

    var body: some View {
        HStack {
            Text(title).font(.cb(21, .heavy)).foregroundStyle(CB.ink)
            Spacer()
            if let actionTitle, let action {
                Button(actionTitle, action: action)
                    .font(.cb(15, .semibold))
                    .foregroundStyle(CB.purple)
                    .buttonStyle(.plain)
            }
        }
        .padding(.top, 16)
        .padding(.bottom, 4)
    }
}

struct EmptyState: View {
    let text: String
    var body: some View {
        Text(text)
            .font(.cb(14))
            .foregroundStyle(CB.muted)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.vertical, 14)
    }
}

struct TagPill: View {
    let text: String
    var pic: Int = 5

    private var colors: (Color, Color) {
        switch pic {
        case 0, 8: return (Color(hex: 0xEADEFF), Color(hex: 0x654194))
        case 1, 4: return (Color(hex: 0xD7F2DC), Color(hex: 0x216444))
        case 9: return (Color(hex: 0xDCECFF), Color(hex: 0x295895))
        default: return (Color(hex: 0xFFEBAE), CB.inkFixed)
        }
    }

    var body: some View {
        Text(text)
            .font(.cb(13, .bold))
            .lineLimit(1)
            .foregroundStyle(colors.1)
            .padding(.horizontal, 11)
            .padding(.vertical, 3)
            .background(colors.0, in: Capsule())
    }
}

struct BannerView: View {
    let text: String
    var kind: String = "error"
    var retry: (() -> Void)? = nil
    var dismiss: (() -> Void)? = nil

    private var bg: Color {
        switch kind {
        case "notice": return CB.noticeBg
        case "sync": return CB.primaryContainer
        default: return CB.errorBg
        }
    }
    private var fg: Color {
        switch kind {
        case "notice": return CB.noticeFg
        case "sync": return CB.onPrimaryContainer
        default: return CB.errorFg
        }
    }

    var body: some View {
        HStack(spacing: 8) {
            Text(text).font(.cb(14)).foregroundStyle(fg).frame(maxWidth: .infinity, alignment: .leading)
            if let retry {
                Button("Retry", action: retry).font(.cb(14, .bold)).foregroundStyle(fg).buttonStyle(.plain)
            }
            if let dismiss {
                Button(action: dismiss) {
                    Image(systemName: "xmark").font(.system(size: 11, weight: .bold)).foregroundStyle(fg)
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 9)
        .background(bg, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
        .padding(.horizontal, 14)
        .padding(.vertical, 3)
    }
}

// MARK: - Inputs

struct CBField: View {
    let label: String
    var placeholder: String = ""
    @Binding var text: String
    var secure: Bool = false
    var keyboard: UIKeyboardType = .default
    var capitalization: TextInputAutocapitalization = .sentences
    var multiline: Bool = false
    var maxLength: Int = 0

    private var limited: Binding<String> {
        Binding(
            get: { text },
            set: { v in text = maxLength > 0 ? String(v.prefix(maxLength)) : v }
        )
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            if !label.isEmpty {
                Text(label).font(.cb(14, .bold)).foregroundStyle(CB.ink)
            }
            Group {
                if secure {
                    SecureField(placeholder, text: limited)
                } else if multiline {
                    TextField(placeholder, text: limited, axis: .vertical).lineLimit(4...10)
                } else {
                    TextField(placeholder, text: limited)
                }
            }
            .font(.cb(16))
            .foregroundStyle(CB.ink)
            .keyboardType(keyboard)
            .textInputAutocapitalization(capitalization)
            .autocorrectionDisabled(keyboard == .emailAddress || keyboard == .URL)
            .padding(.horizontal, 12)
            .padding(.vertical, 11)
            .background(CB.surface, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 10, style: .continuous).stroke(CB.outline, lineWidth: 1))
        }
    }
}

struct SearchBox: View {
    let placeholder: String
    @Binding var text: String

    var body: some View {
        HStack(spacing: 8) {
            Image(systemName: "magnifyingglass").foregroundStyle(CB.muted)
            TextField(placeholder, text: $text)
                .font(.cb(15))
                .foregroundStyle(CB.ink)
                .autocorrectionDisabled()
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .background(CB.surfaceVariant, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
    }
}

struct SelectField: View {
    let label: String
    let value: String
    let options: [(String, String)]
    var enabled: Bool = true
    let onSelect: (String) -> Void

    private var shown: String {
        options.first { $0.0 == value }?.1 ?? (value.isEmpty ? "Choose" : value)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            if !label.isEmpty {
                Text(label).font(.cb(13, .semibold)).foregroundStyle(CB.muted)
            }
            Menu {
                ForEach(options.indices, id: \.self) { index in
                    Button(options[index].1) { onSelect(options[index].0) }
                }
            } label: {
                HStack {
                    Text(shown).font(.cb(15)).foregroundStyle(CB.ink).lineLimit(1)
                    Spacer()
                    Image(systemName: "chevron.down").font(.system(size: 12, weight: .semibold)).foregroundStyle(CB.muted)
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 12)
                .background(CB.surface, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(CB.outline, lineWidth: 1))
            }
            .disabled(!enabled)
            .opacity(enabled ? 1 : 0.5)
        }
    }
}

struct CBDateField: View {
    let label: String
    @Binding var date: Date?
    var clearable: Bool = true

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(label).font(.cb(13, .semibold)).foregroundStyle(CB.muted)
            if let current = date {
                HStack {
                    DatePicker(
                        "",
                        selection: Binding(get: { current }, set: { date = $0 }),
                        displayedComponents: [.date, .hourAndMinute]
                    )
                    .labelsHidden()
                    Spacer()
                    if clearable {
                        Button("Clear") { date = nil }
                            .font(.cb(14, .semibold))
                            .foregroundStyle(CB.purple)
                            .buttonStyle(.plain)
                    }
                }
            } else {
                Button {
                    date = Date().addingTimeInterval(3600)
                } label: {
                    HStack(spacing: 8) {
                        Image(systemName: "calendar")
                        Text("Choose date and time").font(.cb(15))
                    }
                    .foregroundStyle(CB.ink)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 12)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(CB.surface, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(CB.outline, lineWidth: 1))
                }
                .buttonStyle(.plain)
            }
        }
    }
}

// MARK: - Brand pieces

struct AvatarView: View {
    let person: Person?
    var size: CGFloat = 40

    var body: some View {
        Group {
            if let urlString = person?.avatar, let url = URL(string: urlString) {
                AsyncImage(url: url) { image in
                    image.resizable().scaledToFill()
                } placeholder: {
                    Color.clear
                }
            } else {
                ZStack {
                    CB.primaryContainer
                    Text(String((person?.name ?? "?").prefix(1)).uppercased())
                        .font(.cb(max(12, size * 0.42), .bold))
                        .foregroundStyle(CB.onPrimaryContainer)
                }
            }
        }
        .frame(width: size, height: size)
        .clipShape(Circle())
    }
}

struct CoverView: View {
    let url: String?
    let pic: Int

    private var style: (Color, Color, String) {
        switch pic {
        case 0: return (Color(hex: 0xF1E4FF), Color(hex: 0x9B6BD6), "music.note")
        case 1: return (Color(hex: 0xDDF2E3), Color(hex: 0x3E8F65), "basketball.fill")
        case 4: return (Color(hex: 0xDDF2E3), Color(hex: 0x2F7D57), "soccerball")
        case 5: return (Color(hex: 0xFFF0C2), Color(hex: 0xB8891F), "pencil.and.outline")
        case 8: return (Color(hex: 0xE0ECFF), Color(hex: 0x3F6FB0), "camera.fill")
        case 7: return (Color(hex: 0xFFE6D6), Color(hex: 0xC06B3A), "paintpalette.fill")
        default: return (Color(hex: 0xDCECFF), Color(hex: 0x295895), "wrench.and.screwdriver.fill")
        }
    }

    var body: some View {
        if let url, !url.isEmpty, let u = URL(string: url) {
            AsyncImage(url: u) { image in
                image.resizable().scaledToFill()
            } placeholder: {
                placeholder
            }
        } else {
            placeholder
        }
    }

    private var placeholder: some View {
        ZStack {
            LinearGradient(colors: [style.0, style.1.opacity(0.85)], startPoint: .topLeading, endPoint: .bottomTrailing)
            Image(systemName: style.2)
                .font(.system(size: 34, weight: .semibold))
                .foregroundStyle(.white.opacity(0.9))
        }
    }
}

struct BrandMark: View {
    var tint: Color = CB.ink

    var body: some View {
        HStack(spacing: 4) {
            ZStack {
                Text("✿").font(.system(size: 38)).foregroundStyle(tint).rotationEffect(.degrees(-12))
                Text("✿").font(.system(size: 34)).foregroundStyle(CB.yellow).rotationEffect(.degrees(-12))
            }
            Text("CamBuzz")
                .font(.cb(28, .black))
                .kerning(-1.3)
                .foregroundStyle(tint)
        }
    }
}

/// Warm yellow bee panel, used on the welcome and loading screens.
struct BeeArt: View {
    var body: some View {
        ZStack {
            RadialGradient(colors: [Color(hex: 0xFFF0A7), Color(hex: 0xFFE272)], center: .center, startRadius: 10, endRadius: 240)
            VStack(spacing: 6) {
                Text("🐝").font(.system(size: 88))
                Text("CamBuzz").font(.cb(20, .black)).kerning(-0.6).foregroundStyle(CB.inkFixed)
            }
        }
    }
}

struct LoadingView: View {
    var message: String = "Opening your campus hive…"

    var body: some View {
        ZStack {
            CB.bg.ignoresSafeArea()
            VStack(spacing: 18) {
                BeeArt()
                    .frame(width: 150, height: 150)
                    .clipShape(RoundedRectangle(cornerRadius: 36, style: .continuous))
                ProgressView().tint(CB.ink)
                Text(message).font(.cb(15)).foregroundStyle(CB.muted)
            }
        }
    }
}
