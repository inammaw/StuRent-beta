import SwiftUI
import PhotosUI

struct AdmissionView: View {
    @EnvironmentObject var vm: AppModel
    @State private var collegeId = ""
    @State private var name = ""
    @State private var username = ""
    @State private var roll = ""
    @State private var department = ""
    @State private var year = ""
    @State private var semester = ""
    @State private var invite = ""
    @State private var photoItem: PhotosPickerItem?
    @State private var idImage: UIImage?
    @State private var collegeRequest = false
    @State private var localError = ""

    private let yearOptions: [(String, String)] = (1...4).map { ("\($0)", "Year \($0)") }

    private var semesterOptions: [(String, String)] {
        let list: [Int]
        switch year {
        case "1": list = [1, 2]
        case "2": list = [3, 4]
        case "3": list = [5, 6]
        case "4": list = [7, 8]
        default: list = [1, 2, 3, 4, 5, 6, 7, 8]
        }
        return list.map { ("\($0)", "Semester \($0)") }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    BrandMark()
                    Spacer()
                    SoftButton(title: "Sign out", enabled: !vm.busy) { vm.logoutNow() }
                }
                if let application = vm.admission {
                    card(application)
                }
                if vm.busy && vm.phase == "loading" {
                    HStack {
                        Spacer()
                        ProgressView().tint(CB.ink)
                        Spacer()
                    }
                    .padding(.top, 20)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
        .background(CB.bg.ignoresSafeArea())
        .sheet(isPresented: $collegeRequest) {
            CollegeRequestSheet().environmentObject(vm)
        }
        .onChange(of: photoItem) { item in
            guard let item else { return }
            Task {
                if let data = try? await item.loadTransferable(type: Data.self), let image = UIImage(data: data) {
                    idImage = image
                }
            }
        }
    }

    @ViewBuilder
    private func card(_ application: Admission) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: 6) {
                    Image(systemName: "graduationcap.fill").font(.system(size: 13))
                    Text("Student verification").font(.cb(13, .semibold))
                }
                Text(headline(application))
                    .font(.cb(28, .black))
                    .kerning(-1.2)
            }
            .foregroundStyle(CB.inkFixed)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 20)
            .padding(.vertical, 20)
            .background(CB.yellowSoft)

            VStack(alignment: .leading, spacing: 12) {
                if application.status == "suspended" {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Access to your college is temporarily suspended. Contact your campus administrator.")
                            .font(.cb(14))
                        SoftButton(title: "Check status", enabled: !vm.busy) { vm.checkApplication() }
                    }
                    .padding(16)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(CB.surfaceVariant, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                } else if application.status == "pending" {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Application submitted").font(.cb(18, .bold))
                        Text("An administrator at \(pendingCollegeName(application)) will review your ID. Your hive opens after approval.")
                            .font(.cb(14))
                        PrimaryButton(title: "Check status", loading: vm.busy) { vm.checkApplication() }
                    }
                    .padding(16)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(CB.surfaceVariant, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                } else if application.colleges.isEmpty {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("No colleges are accepting registrations right now.").font(.cb(14))
                        HStack(spacing: 8) {
                            SoftButton(title: "Request a college") { collegeRequest = true }
                            SoftButton(title: "Refresh") { vm.checkApplication() }
                        }
                    }
                    .padding(16)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(CB.surfaceVariant, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                } else {
                    if application.status == "rejected" {
                        Text("Your application was declined. Check your details and submit a clear student ID to apply again.")
                            .font(.cb(14)).foregroundStyle(CB.error)
                    }
                    SelectField(
                        label: "College",
                        value: collegeId,
                        options: application.colleges.map { c in
                            (c.id, c.name + ((c.city ?? "").isEmpty ? "" : " · \(c.city ?? "")"))
                        },
                        onSelect: { collegeId = $0 }
                    )
                    Text("Your application goes only to this college. Your campus opens after approval.")
                        .font(.cb(12)).foregroundStyle(CB.muted)
                    Button("Can’t find it? Request a college") { collegeRequest = true }
                        .font(.cb(14, .semibold))
                        .foregroundStyle(CB.purple)
                        .buttonStyle(.plain)
                    CBField(label: "Full name", placeholder: "As shown on your ID", text: $name, maxLength: 80)
                    CBField(label: "Username", placeholder: "e.g. anu_24", text: $username, capitalization: .never, maxLength: 24)
                    CBField(label: "Roll number", text: $roll, capitalization: .characters, maxLength: 40)
                    CBField(label: "Department", text: $department, maxLength: 100)
                    HStack(alignment: .top, spacing: 10) {
                        SelectField(label: "Year", value: year, options: yearOptions) { value in
                            year = value
                            let allowed: [String]
                            switch value {
                            case "1": allowed = ["1", "2"]
                            case "2": allowed = ["3", "4"]
                            case "3": allowed = ["5", "6"]
                            default: allowed = ["7", "8"]
                            }
                            if !allowed.contains(semester) { semester = "" }
                        }
                        SelectField(label: "Semester", value: semester, options: semesterOptions, enabled: !year.isEmpty) { semester = $0 }
                    }
                    CBField(label: "Invite code (optional)", placeholder: "Leave blank if you don’t have one", text: $invite, capitalization: .never, maxLength: 100)

                    PhotosPicker(selection: $photoItem, matching: .images) {
                        HStack(spacing: 12) {
                            if let idImage {
                                Image(uiImage: idImage)
                                    .resizable()
                                    .scaledToFill()
                                    .frame(width: 54, height: 54)
                                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                            } else {
                                Image(systemName: "camera.fill").font(.system(size: 24)).foregroundStyle(CB.ink)
                            }
                            VStack(alignment: .leading, spacing: 2) {
                                Text(idImage == nil ? "Add student ID photo" : "Change student ID photo")
                                    .font(.cb(14, .semibold)).foregroundStyle(CB.ink)
                                Text("JPEG, PNG or WebP · Up to 8 MB")
                                    .font(.cb(12)).foregroundStyle(CB.muted)
                            }
                            Spacer()
                        }
                        .padding(14)
                        .background(CB.surfaceVariant, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                    }
                    .buttonStyle(.plain)

                    Text("Only your college administrators can review your ID. The photo is removed after their decision. Your department, year and semester appear on your campus profile. Your roll number stays private after approval. Classmates can find you by name or @username once approved.")
                        .font(.cb(12)).foregroundStyle(CB.muted)

                    if !localError.isEmpty {
                        Text(localError).font(.cb(14)).foregroundStyle(CB.error)
                    }
                    PrimaryButton(title: vm.busy ? "Submitting…" : "Submit for approval", loading: vm.busy, fullWidth: true) {
                        submit()
                    }
                }
                if let error = vm.error {
                    Text(error).font(.cb(14)).foregroundStyle(CB.error)
                }
            }
            .padding(18)
        }
        .background(CB.surface, in: RoundedRectangle(cornerRadius: 26, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous).stroke(CB.border, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
    }

    private func headline(_ application: Admission) -> String {
        switch application.status {
        case "suspended": return "Campus suspended"
        case "pending": return "Awaiting approval"
        default: return "Join your college"
        }
    }

    private func pendingCollegeName(_ application: Admission) -> String {
        if let name = application.collegeName, !name.isEmpty { return name }
        if let match = application.colleges.first(where: { $0.id == application.college }) { return match.name }
        return "your college"
    }

    private func submit() {
        localError = ""
        let n = name.trimmingCharacters(in: .whitespaces)
        let u = username.trimmingCharacters(in: .whitespaces)
        let r = roll.trimmingCharacters(in: .whitespaces)
        let d = department.trimmingCharacters(in: .whitespaces)
        if collegeId.isEmpty { localError = "Choose your college."; return }
        if n.isEmpty { localError = "Enter your full name."; return }
        let pattern = "^[A-Za-z][A-Za-z0-9_]{2,23}$"
        if u.range(of: pattern, options: .regularExpression) == nil {
            localError = "Start with a letter. Use 3–24 letters, digits or underscores."
            return
        }
        if r.isEmpty { localError = "Enter your roll number."; return }
        if d.isEmpty { localError = "Enter your department."; return }
        if year.isEmpty || semester.isEmpty { localError = "Choose a matching year and semester."; return }
        if idImage == nil { localError = "Choose a student ID photo."; return }
        let fields = [
            "name": n,
            "roll": r,
            "department": d,
            "year": year,
            "semester": semester,
            "college": collegeId,
            "username": u,
            "invite": invite.trimmingCharacters(in: .whitespaces),
        ]
        Task { await vm.submitApplication(fields, image: idImage) }
    }
}
