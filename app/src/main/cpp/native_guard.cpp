/*
 * Native anti-tamper guard for MSi Music.
 *
 * Provides lightweight root, debugger, hooking-framework and signing-certificate
 * checks. Native symbols are registered dynamically in JNI_OnLoad so only
 * JNI_OnLoad is exported from the resulting shared library.
 *
 * The trusted signing certificate is supplied by the Gradle build (derived from
 * the configured signing keystore) and by the known release fingerprints in
 * guard_strings.h. Rebuilding with a different keystore therefore does not
 * require regenerating guard_strings.h.
 */

#include <jni.h>

#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <unistd.h>

#include "guard_strings.h"

namespace {

constexpr char kDecodeKey = 0x5A;
constexpr size_t kCertSha256Length = 64;

constexpr jint kFlagRooted = 1 << 0;
constexpr jint kFlagDebugged = 1 << 1;
constexpr jint kFlagHooked = 1 << 2;

template <size_t N>
inline void decode(const unsigned char (&src)[N], char (&dst)[N + 1]) {
    // Volatile key prevents the compiler from constant-folding the decode loop
    // and emitting the plaintext strings into the binary.
    volatile char key = kDecodeKey;
    for (size_t i = 0; i < N; ++i) {
        dst[i] = static_cast<char>(src[i] ^ key);
    }
    dst[N] = '\0';
}

template <size_t N>
bool fileExists(const unsigned char (&encodedPath)[N]) {
    char path[N + 1];
    decode(encodedPath, path);
    return access(path, F_OK) == 0;
}

bool isRooted() {
    if (fileExists(msiguard::kRootSystemBinSu) ||
        fileExists(msiguard::kRootSystemXbinSu) ||
        fileExists(msiguard::kRootSbinSu) ||
        fileExists(msiguard::kRootSuBinSu) ||
        fileExists(msiguard::kRootVendorBinSu) ||
        fileExists(msiguard::kRootAdbMagisk) ||
        fileExists(msiguard::kRootAdbModules) ||
        fileExists(msiguard::kRootSuperuserApk)) {
        return true;
    }

    char su[sizeof(msiguard::kSu) + 1];
    decode(msiguard::kSu, su);

    const char* pathEnv = getenv("PATH");
    if (pathEnv == nullptr) {
        return false;
    }

    const char* cursor = pathEnv;
    while (*cursor != '\0') {
        const char* separator = strchr(cursor, ':');
        const size_t dirLength = separator != nullptr
                ? static_cast<size_t>(separator - cursor)
                : strlen(cursor);

        if (dirLength > 0 && dirLength < 400) {
            char candidate[512];
            memcpy(candidate, cursor, dirLength);
            candidate[dirLength] = '/';
            memcpy(candidate + dirLength + 1, su, strlen(su) + 1);
            if (access(candidate, X_OK) == 0) {
                return true;
            }
        }

        if (separator == nullptr) {
            break;
        }
        cursor = separator + 1;
    }
    return false;
}

bool isTraced() {
    char statusPath[sizeof(msiguard::kProcStatus) + 1];
    decode(msiguard::kProcStatus, statusPath);

    char tracerToken[sizeof(msiguard::kTracerPid) + 1];
    decode(msiguard::kTracerPid, tracerToken);

    FILE* file = fopen(statusPath, "r");
    if (file == nullptr) {
        return false;
    }

    char line[256];
    bool traced = false;
    while (fgets(line, sizeof(line), file) != nullptr) {
        if (strncmp(line, tracerToken, strlen(tracerToken)) == 0) {
            const char* value = line + strlen(tracerToken);
            while (*value == ' ' || *value == '\t') {
                ++value;
            }
            if (atoi(value) > 0) {
                traced = true;
            }
            break;
        }
    }

    fclose(file);
    return traced;
}

template <size_t N>
bool mapsContainToken(const char* mapsPath, const unsigned char (&encodedToken)[N]) {
    char token[N + 1];
    decode(encodedToken, token);

    FILE* file = fopen(mapsPath, "r");
    if (file == nullptr) {
        return false;
    }

    char line[4096];
    bool found = false;
    while (fgets(line, sizeof(line), file) != nullptr) {
        if (strstr(line, token) != nullptr) {
            found = true;
            break;
        }
    }

    fclose(file);
    return found;
}

bool hasHooks() {
    char mapsPath[sizeof(msiguard::kProcMaps) + 1];
    decode(msiguard::kProcMaps, mapsPath);

    return mapsContainToken(mapsPath, msiguard::kHookFrida) ||
           mapsContainToken(mapsPath, msiguard::kHookGadget) ||
           mapsContainToken(mapsPath, msiguard::kHookXposed) ||
           mapsContainToken(mapsPath, msiguard::kHookSubstrate) ||
           mapsContainToken(mapsPath, msiguard::kHookZygisk) ||
           mapsContainToken(mapsPath, msiguard::kHookMagisk);
}

jint checkEnvironment(JNIEnv* /* env */, jobject /* thiz */) {
    jint flags = 0;
    if (isRooted()) {
        flags |= kFlagRooted;
    }
    if (isTraced()) {
        flags |= kFlagDebugged;
    }
    if (hasHooks()) {
        flags |= kFlagHooked;
    }
    return flags;
}

bool constantTimeEquals(const char* lhs, const char* rhs, size_t length) {
    unsigned char diff = 0;
    for (size_t i = 0; i < length; ++i) {
        diff |= static_cast<unsigned char>(lhs[i] ^ rhs[i]);
    }
    return diff == 0;
}

template <size_t N>
bool matchesEncodedCert(
        const char* provided,
        size_t providedLength,
        const unsigned char (&encoded)[N]
) {
    static_assert(N == kCertSha256Length, "Certificate fingerprint must be 64 hex characters");
    if (providedLength != N) {
        return false;
    }
    char expected[N + 1];
    decode(encoded, expected);
    return constantTimeEquals(provided, expected, N);
}

bool matchesConfiguredCert(const char* provided, size_t providedLength, const char* configured) {
    if (configured == nullptr) {
        return false;
    }
    const size_t configuredLength = strlen(configured);
    if (configuredLength != kCertSha256Length || providedLength != configuredLength) {
        return false;
    }
    return constantTimeEquals(provided, configured, kCertSha256Length);
}

jboolean verifySignature(
        JNIEnv* env,
        jobject /* thiz */,
        jstring certSha256,
        jstring configuredSha256
) {
    if (certSha256 == nullptr) {
        return JNI_FALSE;
    }

    const char* provided = env->GetStringUTFChars(certSha256, nullptr);
    if (provided == nullptr) {
        return JNI_FALSE;
    }

    const char* configured = nullptr;
    if (configuredSha256 != nullptr) {
        configured = env->GetStringUTFChars(configuredSha256, nullptr);
    }

    const size_t providedLength = strlen(provided);
    const bool matches =
            matchesEncodedCert(provided, providedLength, msiguard::kTrustedCertCurrent) ||
            matchesEncodedCert(provided, providedLength, msiguard::kTrustedCertLegacy) ||
            matchesConfiguredCert(provided, providedLength, configured);

    if (configured != nullptr) {
        env->ReleaseStringUTFChars(configuredSha256, configured);
    }
    env->ReleaseStringUTFChars(certSha256, provided);
    return matches ? JNI_TRUE : JNI_FALSE;
}

} // namespace

extern "C" JNIEXPORT jint JNI_OnLoad(JavaVM* vm, void* /* reserved */) {
    JNIEnv* env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) != JNI_OK) {
        return JNI_ERR;
    }

    jclass guardClass = env->FindClass("com/msi/music/core/security/NativeGuard");
    if (guardClass == nullptr) {
        env->ExceptionClear();
        return JNI_ERR;
    }

    static const JNINativeMethod methods[] = {
            {"checkEnvironment", "()I", reinterpret_cast<void*>(checkEnvironment)},
            {"verifySignature", "(Ljava/lang/String;Ljava/lang/String;)Z", reinterpret_cast<void*>(verifySignature)},
    };

    const jint result = env->RegisterNatives(
            guardClass,
            methods,
            static_cast<jint>(sizeof(methods) / sizeof(methods[0]))
    );
    env->DeleteLocalRef(guardClass);
    if (result != JNI_OK) {
        env->ExceptionClear();
        return JNI_ERR;
    }

    return JNI_VERSION_1_6;
}
