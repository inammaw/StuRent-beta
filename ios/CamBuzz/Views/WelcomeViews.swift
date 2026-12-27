import SwiftUI
import Combine

enum AuthMode: String, Identifiable {
    case login, register, otp, forgot
    var id: String { rawValue }
}

struct WelcomeView: View {
    @EnvironmentObject var vm: AppModel
    @State private var mode: AuthMode?
    @State private var collegeRequest = false

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 0) {
                    VStack(alignment: .leading, spacing: 14) {
                        BrandMark()
                        VStack(alignment: .leading, spacing: 0) {
                            Text("Find your").font(.cb(37, .black)).kerning(-2.2).foregroundStyle(CB.ink)
                            Text("campus hive.").font(.cb(37, .black)).kerning(-2.2).foregroundStyle(CB.purple)
                        }
                        Text("Make plans, meet people, and find what you need for college.")
                            .font(.cb(16))
                            .foregroundStyle(CB.muted)
                        HStack(spacing: 10) {
                            PrimaryButton(title: "Sign in") {
                                vm.clearError()
                                vm.feedback = ""
                                mode = .login
                            }
                            .frame(maxWidth: .infinity)
                            SoftButton(title: "Create account") {
                                vm.clearError()
                                vm.feedback = ""
                                mode = .register
                            }
                            .frame(maxWidth: .infinity)
                        }
                        .frame(height: 48)
                        Button {
                            collegeRequest = true
                        } label: {
                            HStack(spacing: 6) {
                                Image(systemName: "graduationcap.fill")
                                Text("Request a college").font(.cb(15, .semibold))
                            }
                            .foregroundStyle(CB.purple)
                        }
                        .buttonStyle(.plain)
                        if vm.api.signedIn {
                            SoftButton(title: "Try again", fullWidth: true, enabled: !vm.busy) {
                                vm.retryConnect()
                            }
                            .frame(height: 46)
                        }
                    }
                    .padding(.horizontal, 8)
                    .padding(.vertical, 16)

                    BeeArt()
                        .frame(height: 235)
                        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
                }
                .padding(14)
                .background(CB.surface, in: RoundedRectangle(cornerRadius: 28, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 28, style: .continuous).stroke(CB.border, lineWidth: 1))

                if let error = vm.error {
                    Text(error)
                        .font(.cb(14))
                        .foregroundStyle(CB.errorFg)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 10)
                        .background(CB.errorBg, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                }

                HStack(spacing: 0) {
                    featurePill("calendar", "Campus events")
                    featurePill("person.3.fill", "Student clubs")
                    featurePill("storefront.fill", "Marketplace")
                }
                .padding(.vertical, 10)
            }
            .padding(.horizontal, 14)
            .padding(.top, 12)
            .padding(.bottom, 20)
        }
        .background(CB.bg.ignoresSafeArea())
        .sheet(item: $mode) { selected in
            AuthSheet(initialMode: selected)
                .environmentObject(vm)
        }
        .sheet(isPresented: $collegeRequest) {
            CollegeRequestSheet()
                .environmentObject(vm)
        }
    }

    private func featurePill(_ icon: String, _ text: String) -> some View {
        HStack(spacing: 5) {
            Image(systemName: icon).font(.system(size: 13)).foregroundStyle(CB.muted)
            Text(text).font(.cb(12, .bold)).foregroundStyle(CB.muted).lineLimit(1)
        }
        .frame(maxWidth: .infinity)
    }
}

struct AuthSheet: View {
    @EnvironmentObject var vm: AppModel
    @Environment(\.dismiss) private var dismiss
    @State private var mode: AuthMode
    @State private var email = ""
    @State private var password = ""
    @State private var confirm = ""
    @State private var token = ""
    @State private var origin: AuthMode = .login
    @State private var resendAt: Date?
    @State private var secondsLeft = 0
    @State private var localInfo = ""
    @State private var collegeRequest = false

    private let timer = Timer.publish(every: 1, on: .main, in: .common).autoconnect()

    init(initialMode: AuthMode) {
        _mode = State(initialValue: initialMode)
    }

    private var title: String {
        switch mode {
        case .otp: return "Check your email"
        case .register: return "Create account"
        case .forgot: return "Reset password"
        case .login: return "Sign in"
        }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                if mode != .forgot {
                    HStack {
                        Text("CamBuzz").font(.cb(28, .black)).kerning(-1.2).foregroundStyle(CB.inkFixed)
                        Spacer()
                        Text("🐝").font(.system(size: 56))
                    }
                    .padding(.horizontal, 20)
                    .padding(.vertical, 6)
                    .background(CB.yellowSoft)
                }
                VStack(alignment: .leading, spacing: 12) {
                    HStack {
                        Text(title).font(.cb(21, .heavy)).foregroundStyle(CB.ink)
                        Spacer()
                        Button {
                            dismiss()
                        } label: {
                            Image(systemName: "xmark").font(.system(size: 15, weight: .semibold)).foregroundStyle(CB.ink)
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(.bottom, 2)

                    switch mode {
                    case .register:
                        CBField(label: "Email", text: $email, keyboard: .emailAddress, capitalization: .never, maxLength: 254)
                        CBField(label: "Password", text: $password, secure: true, maxLength: 72)
                        Text("Use at least 12 characters. We’ll send a code to verify your email.")
                            .font(.cb(12)).foregroundStyle(CB.muted)
                        CBField(label: "Confirm password", text: $confirm, secure: true, maxLength: 72)
                        PrimaryButton(title: "Send verification code", loading: vm.busy, fullWidth: true) {
                            Task {
                                let value = email
                                let needsCode = await vm.signUpAccount(email, password, confirm)
                                if needsCode {
                                    email = vm.pendingEmail.isEmpty ? value : vm.pendingEmail
                                    origin = .register
                                    resendAt = Date().addingTimeInterval(60)
                                    step(to: .otp)
                                }
                            }
                        }
                        extras
                        switchLink("Already registered? Sign in") { step(to: .login) }
                    case .otp:
                        Text("Enter the one-time code sent to \(vm.pendingEmail.isEmpty ? email : vm.pendingEmail).")
                            .font(.cb(14)).foregroundStyle(CB.muted)
                        CBField(
                            label: "Email code",
                            placeholder: "••••••",
                            text: Binding(get: { token }, set: { token = String($0.filter { $0.isNumber }.prefix(10)) }),
                            keyboard: .numberPad,
                            capitalization: .never
                        )
                        PrimaryButton(title: "Verify code", loading: vm.busy, fullWidth: true) {
                            Task { await vm.verifyEmailCode(vm.pendingEmail.isEmpty ? email : email, token) }
                        }
                        HStack(spacing: 10) {
                            SoftButton(
                                title: secondsLeft > 0 ? "Resend in \(secondsLeft)s" : "Resend code",
                                enabled: secondsLeft == 0 && !vm.busy
                            ) {
                                Task {
                                    vm.clearError()
                                    await vm.resendEmailCode()
                                    if vm.error == nil {
                                        resendAt = Date().addingTimeInterval(60)
                                        localInfo = "New code requested. Use the latest email."
                                    }
                                }
                            }
                            Button {
                                vm.clearError()
                                localInfo = ""
                                step(to: origin)
                            } label: {
                                Text("Change email").font(.cb(15, .bold)).foregroundStyle(CB.purple)
                            }
                            .buttonStyle(.plain)
                            .disabled(vm.busy)
                        }
                        if !localInfo.isEmpty {
                            Text(localInfo).font(.cb(12)).foregroundStyle(CB.purple)
                        }
                        Text("The email can take a minute. Check spam too.")
                            .font(.cb(12)).foregroundStyle(CB.muted)
                            .frame(maxWidth: .infinity, alignment: .center)
                    case .forgot:
                        Text("We email you a link to set a new password. Open the link in a browser, then sign in here with the new password.")
                            .font(.cb(14)).foregroundStyle(CB.muted)
                        CBField(label: "Email", text: $email, keyboard: .emailAddress, capitalization: .never, maxLength: 254)
                        PrimaryButton(title: "Send reset link", loading: vm.busy, fullWidth: true) {
                            Task { await vm.recoverPassword(email) }
                        }
                        if !vm.feedback.isEmpty {
                            Text(vm.feedback).font(.cb(12)).foregroundStyle(CB.purple)
                        }
                        switchLink("Back to sign in") { step(to: .login) }
                    case .login:
                        CBField(label: "Email", text: $email, keyboard: .emailAddress, capitalization: .never, maxLength: 254)
                        CBField(label: "Password", text: $password, secure: true, maxLength: 72)
                        Button {
                            vm.clearError()
                            step(to: .forgot)
                        } label: {
                            Text("Forgot password?")
                                .font(.cb(14, .semibold))
                                .foregroundStyle(CB.purple)
                                .frame(maxWidth: .infinity, alignment: .trailing)
                        }
                        .buttonStyle(.plain)
                        PrimaryButton(title: vm.busy ? "Please wait…" : "Sign in", loading: vm.busy, fullWidth: true) {
                            Task { await vm.signInPassword(email, password) }
                        }
                        SoftButton(title: "Email me a code", fullWidth: true, enabled: !vm.busy) {
                            Task {
                                vm.clearError()
                                let value = email
                                await vm.requestLoginCode(value)
                                if vm.error == nil {
                                    email = vm.pendingEmail.isEmpty ? value : vm.pendingEmail
                                    origin = .login
                                    resendAt = Date().addingTimeInterval(60)
                                    step(to: .otp)
                                }
                            }
                        }
                        extras
                        switchLink("Create an account") { step(to: .register) }
                    }

                    if let error = vm.error {
                        Text(error)
                            .font(.cb(14))
                            .foregroundStyle(CB.errorFg)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 10)
                            .background(CB.errorBg, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                    }
                }
                .padding(.horizontal, 22)
                .padding(.vertical, 16)
            }
        }
        .background(CB.surface.ignoresSafeArea())
        .presentationDragIndicator(.visible)
        .onReceive(timer) { now in
            if let resendAt {
                secondsLeft = max(0, Int(ceil(resendAt.timeIntervalSince(now))))
            } else {
                secondsLeft = 0
            }
        }
        .onChange(of: vm.phase) { newPhase in
            if newPhase == "main" || newPhase == "registration" {
                dismiss()
            }
        }
        .sheet(isPresented: $collegeRequest) {
            CollegeRequestSheet().environmentObject(vm)
        }
    }

    private var extras: some View {
        VStack(alignment: .leading, spacing: 10) {
            Button {
                collegeRequest = true
            } label: {
                HStack(spacing: 6) {
                    Image(systemName: "graduationcap.fill")
                    Text("Request a college").font(.cb(15, .semibold))
                }
                .foregroundStyle(CB.purple)
            }
            .buttonStyle(.plain)

            if vm.googleAvailable {
                Button {
                    vm.clearError()
                    Task { await vm.signInWithGoogle() }
                } label: {
                    HStack(spacing: 9) {
                        Text("G").font(.cb(17, .black)).foregroundStyle(Color(hex: 0x4285F4))
                        Text("Continue with Google").font(.cb(15, .bold))
                    }
                    .foregroundStyle(CB.ink)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                    .background(CB.surfaceVariant, in: Capsule())
                }
                .buttonStyle(.plain)
                .disabled(vm.busy)
            }
        }
    }

    private func switchLink(_ title: String, action: @escaping () -> Void) -> some View {
        Button {
            vm.clearError()
            action()
        } label: {
            Text(title)
                .font(.cb(15, .bold))
                .foregroundStyle(CB.purple)
                .frame(maxWidth: .infinity, alignment: .center)
        }
        .buttonStyle(.plain)
    }

    private func step(to next: AuthMode) {
        if mode == .otp && next != .otp { token = "" }
        mode = next
    }
}

struct CollegeRequestSheet: View {
    @EnvironmentObject var vm: AppModel
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var city = ""
    @State private var site = ""
    @State private var email = ""
    @State private var submitted = false
    @State private var localError = ""

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Text("Request a college").font(.cb(21, .heavy)).foregroundStyle(CB.ink)
                    Spacer()
                    Button {
                        dismiss()
                    } label: {
                        Image(systemName: "xmark").font(.system(size: 15, weight: .semibold)).foregroundStyle(CB.ink)
                    }
                    .buttonStyle(.plain)
                }
                if submitted {
                    Text("Request received. The main administrator reviews new colleges. Duplicate requests are grouped.")
                        .font(.cb(14))
                    Text("Check the college list during registration once your campus has an active administrator.")
                        .font(.cb(14)).foregroundStyle(CB.muted)
                    PrimaryButton(title: "Done", fullWidth: true) { dismiss() }
                } else {
                    Text("Can’t find your college? Send its official details for review. No student ID is needed here.")
                        .font(.cb(14)).foregroundStyle(CB.muted)
                    CBField(label: "College name", text: $name, maxLength: 140)
                    CBField(label: "City or campus", text: $city, maxLength: 80)
                    CBField(label: "Official college website", placeholder: "https://college.edu", text: $site, keyboard: .URL, capitalization: .never, maxLength: 240)
                    CBField(label: "Your contact email", text: $email, keyboard: .emailAddress, capitalization: .never, maxLength: 254)
                    Text("Only the main administrator can review these details. One request per email per hour.")
                        .font(.cb(12)).foregroundStyle(CB.muted)
                    if !localError.isEmpty {
                        Text(localError).font(.cb(14)).foregroundStyle(CB.error)
                    }
                    PrimaryButton(title: "Submit request", loading: vm.busy, fullWidth: true) {
                        localError = ""
                        let n = name.trimmingCharacters(in: .whitespaces)
                        let c = city.trimmingCharacters(in: .whitespaces)
                        let s = site.trimmingCharacters(in: .whitespaces)
                        let e = email.trimmingCharacters(in: .whitespaces)
                        if n.count < 3 || c.count < 2 || !s.hasPrefix("https://") || !e.contains("@") {
                            localError = "Check your college details and official website, then try again."
                            return
                        }
                        Task {
                            let ok = await vm.requestCollege([
                                "college_name": n,
                                "city_name": c,
                                "site": s,
                                "email": e,
                            ])
                            if ok { submitted = true }
                        }
                    }
                    if let error = vm.error {
                        Text(error).font(.cb(14)).foregroundStyle(CB.errorFg)
                    }
                }
            }
            .padding(20)
        }
        .background(CB.surface.ignoresSafeArea())
        .presentationDetents([.large])
    }
}
