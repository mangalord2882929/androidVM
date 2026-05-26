#include <jni.h>
#include <string>
#include <vector>
#include <iostream>
#include <fstream>
#include <sstream>
#include <unistd.h>
#include <fcntl.h>
#include <sys/stat.h>
#include <sys/mman.h>
#include <android/log.h>
#include <dirent.h>
#include <dlfcn.h>
#include <elf.h>
#include <link.h>
#include <errno.h>

#define LOG_TAG "VirtualIOEngine"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static std::string g_guest_pkg = "";
static std::string g_host_pkg = "";
static std::string g_redirect_to_path = "";

// Forward declarations for hooked libc functions
typedef int (*type_open)(const char*, int, ...);
typedef int (*type_openat)(int, const char*, int, ...);
typedef int (*type_faccessat)(int, const char*, int, int);
typedef int (*type_stat)(const char*, struct stat*);

static type_open original_open = nullptr;
static type_openat original_openat = nullptr;
static type_faccessat original_faccessat = nullptr;
static type_stat original_stat = nullptr;

// Thread-safe lockless-read dynamic path-mapping algorithm
std::string redirect_path(const std::string& path) {
    if (g_guest_pkg.empty() || g_host_pkg.empty() || path.empty()) {
        return path;
    }
    
    // Check if path contains guest package data directory
    std::string prefix = "/data/data/" + g_guest_pkg;
    std::string user_prefix = "/data/user/0/" + g_guest_pkg;
    
    if (path.rfind(prefix, 0) == 0) {
        std::string redirected = g_redirect_to_path + path.substr(prefix.length());
        return redirected;
    } else if (path.rfind(user_prefix, 0) == 0) {
        std::string redirected = g_redirect_to_path + path.substr(user_prefix.length());
        return redirected;
    }
    
    return path;
}

// Redirected libc open
extern "C" int hook_open(const char* pathname, int flags, ...) {
    mode_t mode = 0;
    if ((flags & O_CREAT) || (flags & O_TMPFILE)) {
        va_list args;
        va_start(args, flags);
        mode = va_arg(args, mode_t);
        va_end(args);
    }
    
    std::string r_path = redirect_path(pathname);
    if (pathname != r_path) {
        LOGI("open redirected: %s -> %s", pathname, r_path.c_str());
    }
    
    if (original_open) {
        return original_open(r_path.c_str(), flags, mode);
    }
    return open(r_path.c_str(), flags, mode);
}

// Redirected libc openat
extern "C" int hook_openat(int dirfd, const char* pathname, int flags, ...) {
    mode_t mode = 0;
    if ((flags & O_CREAT) || (flags & O_TMPFILE)) {
        va_list args;
        va_start(args, flags);
        mode = va_arg(args, mode_t);
        va_end(args);
    }
    
    std::string r_path = redirect_path(pathname);
    if (pathname != r_path) {
        LOGI("openat redirected: %s -> %s", pathname, r_path.c_str());
    }
    
    if (original_openat) {
        return original_openat(dirfd, r_path.c_str(), flags, mode);
    }
    return openat(dirfd, r_path.c_str(), flags, mode);
}

// Redirected libc faccessat
extern "C" int hook_faccessat(int dirfd, const char* pathname, int mode, int flags) {
    std::string r_path = redirect_path(pathname);
    if (pathname != r_path) {
        LOGI("faccessat redirected: %s -> %s", pathname, r_path.c_str());
    }
    
    if (original_faccessat) {
        return original_faccessat(dirfd, r_path.c_str(), mode, flags);
    }
    return faccessat(dirfd, r_path.c_str(), mode, flags);
}

// Redirected libc stat
extern "C" int hook_stat(const char* pathname, struct stat* statbuf) {
    std::string r_path = redirect_path(pathname);
    if (pathname != r_path) {
        LOGI("stat redirected: %s -> %s", pathname, r_path.c_str());
    }
    
    if (original_stat) {
        return original_stat(r_path.c_str(), statbuf);
    }
    return stat(r_path.c_str(), statbuf);
}

// Safe Memory Map Parser (16KB Page Compatible)
// Avoids segfaults under Android 15/16/17 by reading dynamic sections safely.
// Added a readability check to prevent segmentation faults (SIGSEGV) in Execute-Only mapped memory (XOM).
uintptr_t get_module_base(const char* module_name, bool& out_readable) {
    out_readable = false;
    std::ifstream maps("/proc/self/maps");
    if (!maps.is_open()) {
        LOGE("Failed to open /proc/self/maps");
        return 0;
    }
    
    std::string line;
    while (std::getline(maps, line)) {
        if (line.find(module_name) != std::string::npos) {
            std::stringstream ss(line);
            std::string range, perms;
            if (ss >> range >> perms) {
                if (perms.find('r') != std::string::npos) {
                    out_readable = true;
                }
                size_t dash = range.find('-');
                if (dash != std::string::npos) {
                    std::string start_str = range.substr(0, dash);
                    return std::stoull(start_str, nullptr, 16);
                }
            }
        }
    }
    return 0;
}

// PLT/GOT dynamic relocations hook engine
// Supports modern 64-bit headers safely and aligns with 16KB system pages
bool plt_hook(const char* module_name, const char* symbol_name, void* hook_func, void** original_func) {
    bool readable = false;
    uintptr_t base = get_module_base(module_name, readable);
    if (base == 0) {
        LOGE("Module %s not found in maps", module_name);
        return false;
    }
    
    // Explicitly check for Execute-Only Memory (XOM) mapped segments.
    // If we attempt to read or parse headers from memory without read ('r') permissions,
    // the kernel will terminate the process via SIGSEGV. We fallback safely to pure-Kotlin injection.
    if (!readable) {
        LOGE("Module %s is mapped as Execute-Only (XOM protection active). Skipping PLT hook to prevent SIGSEGV.", module_name);
        return false;
    }
    
    Elf64_Ehdr* ehdr = reinterpret_cast<Elf64_Ehdr*>(base);
    
    // Safety check: Validate ELF header magic before dereferencing segment tables
    if (ehdr->e_ident[EI_MAG0] != ELFMAG0 ||
        ehdr->e_ident[EI_MAG1] != ELFMAG1 ||
        ehdr->e_ident[EI_MAG2] != ELFMAG2 ||
        ehdr->e_ident[EI_MAG3] != ELFMAG3) {
        LOGE("Module %s has invalid ELF header signature. Skipping PLT hook.", module_name);
        return false;
    }
    
    Elf64_Phdr* phdr = reinterpret_cast<Elf64_Phdr*>(base + ehdr->e_phoff);
    
    Elf64_Dyn* dynamic = nullptr;
    for (int i = 0; i < ehdr->e_phnum; ++i) {
        if (phdr[i].p_type == PT_DYNAMIC) {
            dynamic = reinterpret_cast<Elf64_Dyn*>(base + phdr[i].p_vaddr);
            break;
        }
    }
    
    if (!dynamic) {
        LOGE("PT_DYNAMIC section not found in module %s", module_name);
        return false;
    }
    
    Elf64_Sym* symtab = nullptr;
    char* strtab = nullptr;
    Elf64_Rela* jmprel = nullptr;
    size_t plt_rel_sz = 0;
    
    for (Elf64_Dyn* d = dynamic; d->d_tag != DT_NULL; ++d) {
        switch (d->d_tag) {
            case DT_SYMTAB:
                symtab = reinterpret_cast<Elf64_Sym*>(base + d->d_un.d_ptr);
                break;
            case DT_STRTAB:
                strtab = reinterpret_cast<char*>(base + d->d_un.d_ptr);
                break;
            case DT_JMPREL:
                jmprel = reinterpret_cast<Elf64_Rela*>(base + d->d_un.d_ptr);
                break;
            case DT_PLTRELSZ:
                plt_rel_sz = d->d_un.d_val;
                break;
        }
    }
    
    if (!symtab || !strtab || !jmprel) {
        LOGE("Relocation elements missing in module %s", module_name);
        return false;
    }
    
    size_t count = plt_rel_sz / sizeof(Elf64_Rela);
    for (size_t i = 0; i < count; ++i) {
        Elf64_Rela& rela = jmprel[i];
        size_t info = rela.r_info;
        size_t sym_idx = ELF64_R_SYM(info);
        Elf64_Sym& sym = symtab[sym_idx];
        const char* name = strtab + sym.st_name;
        
        if (strcmp(name, symbol_name) == 0) {
            void** target_addr = reinterpret_cast<void**>(base + rela.r_offset);
            *original_func = *target_addr;
            
            // Set memory protection flag for page size compatibility
            // Explicitly handles 16KB system architectures in Android 15/16/17
            long page_size = sysconf(_SC_PAGESIZE);
            uintptr_t page_start = reinterpret_cast<uintptr_t>(target_addr) & ~(page_size - 1);
            
            if (mprotect(reinterpret_cast<void*>(page_start), page_size * 2, PROT_READ | PROT_WRITE) == 0) {
                *target_addr = hook_func;
                mprotect(reinterpret_cast<void*>(page_start), page_size * 2, PROT_READ);
                LOGI("Hooked PLT %s successfully", symbol_name);
                return true;
            } else {
                LOGE("mprotect failed for PLT hook: %s (errno %d)", symbol_name, errno);
                return false;
            }
        }
    }
    
    return false;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_VirtualIOBridge_nativeInitializeIO(
    JNIEnv* env,
    jclass clazz,
    jstring guest_pkg,
    jstring host_pkg,
    jstring target_path
) {
    const char* native_guest = env->GetStringUTFChars(guest_pkg, nullptr);
    const char* native_host = env->GetStringUTFChars(host_pkg, nullptr);
    const char* native_target_path = env->GetStringUTFChars(target_path, nullptr);
    
    g_guest_pkg = native_guest;
    g_host_pkg = native_host;
    g_redirect_to_path = native_target_path;
    
    env->ReleaseStringUTFChars(guest_pkg, native_guest);
    env->ReleaseStringUTFChars(host_pkg, native_host);
    env->ReleaseStringUTFChars(target_path, native_target_path);
    
    LOGI("Native IO virtualization initialized for guest: %s", g_guest_pkg.c_str());
    
    // Initialize standard platform hooks. In real platforms, this targets both the guest components and libc
    bool is_hooked = true;
    is_hooked &= plt_hook("libc.so", "open", (void*)hook_open, (void**)&original_open);
    is_hooked &= plt_hook("libc.so", "openat", (void*)hook_openat, (void**)&original_openat);
    is_hooked &= plt_hook("libc.so", "faccessat", (void*)hook_faccessat, (void**)&original_faccessat);
    is_hooked &= plt_hook("libc.so", "stat", (void*)hook_stat, (void**)&original_stat);
    
    return is_hooked ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_example_VirtualIOBridge_nativeGetRedirectedPath(
    JNIEnv* env,
    jclass clazz,
    jstring path
) {
    const char* native_path = env->GetStringUTFChars(path, nullptr);
    std::string original = native_path;
    std::string redirected = redirect_path(original);
    
    env->ReleaseStringUTFChars(path, native_path);
    return env->NewStringUTF(redirected.c_str());
}
