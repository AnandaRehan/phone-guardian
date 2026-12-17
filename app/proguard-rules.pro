# Project-specific R8 rules. Default Android and library consumer rules apply automatically.

# Shizuku loads the user service reflectively from the APK and calls its
# constructors / AIDL binder directly.
-keep class com.ehan.phoneguardian.data.GuardianUserService {
    public <init>();
    public <init>(android.content.Context);
    public *;
}
-keep class com.ehan.phoneguardian.data.IGuardianService { *; }
-keep class com.ehan.phoneguardian.data.IGuardianService$* { *; }
