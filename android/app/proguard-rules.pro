# OkHttp checks for optional TLS libraries that this app does not include.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
# Tink (used by security-crypto) references errorprone annotations that are not packaged.
-dontwarn com.google.errorprone.annotations.**
