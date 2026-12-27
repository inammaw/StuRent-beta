import Foundation
import Security

/// Stores the sign-in secrets in the Keychain instead of UserDefaults.
///
/// A refresh token is the long-lived credential of the account. UserDefaults is not encrypted
/// at rest and is written into the app's preferences file, which is copied by device backup and
/// is readable in a device image. The Keychain keeps the same values out of that file.
///
/// The non-secret campus fields (account id, email, expiry) stay in UserDefaults: encrypting
/// them buys nothing and slows the read at launch.
final class KeychainStore {
    private let service = "com.cambuzz.app.session"

    private func query(_ key: String) -> [String: Any] {
        return [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: key,
        ]
    }

    func read(_ key: String) -> String? {
        var base = query(key)
        base[kSecReturnData as String] = true
        base[kSecMatchLimit as String] = kSecMatchLimitOne

        var item: CFTypeRef?
        let status = SecItemCopyMatching(base as CFDictionary, &item)
        guard status == errSecSuccess, let data = item as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }

    func write(_ key: String, _ value: String?) {
        guard let value, !value.isEmpty else {
            delete(key)
            return
        }
        let data = Data(value.utf8)
        var base = query(key)
        base[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlock

        // Update in place when the item exists; a first sign-in creates it.
        let status = SecItemUpdate(base as CFDictionary, [kSecValueData as String: data] as CFDictionary)
        if status == errSecItemNotFound {
            var create = base
            create[kSecValueData as String] = data
            SecItemAdd(create as CFDictionary, nil)
        }
    }

    func delete(_ key: String) {
        SecItemDelete(query(key) as CFDictionary)
    }

    func clear() {
        SecItemDelete([
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
        ] as CFDictionary)
    }
}
