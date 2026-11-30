# Room and Compose ship their own consumer rules; add app-specific keeps here if R8 breaks something.

# ML Kit creates its component registrars by reflection from manifest meta-data. The keep rule that ships with
# firebase-components keeps the class but not its constructor, so R8 strips it: no components get registered,
# and the GenAI client fails with a NullPointerException (no SharedPrefManager).
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    public <init>();
    public java.util.List getComponents();
}

# R8 strips reflection-only code across the on-device AI stack; keep it whole rather than chase it class by class.
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_genai_** { *; }
-keep class androidx.appfunctions.** { *; }
-keep class com.vdhsn.saff.launcher.*AppFunctionInventory* { *; }
-keep class com.vdhsn.saff.launcher.SaffAppFunctionService { *; }
-keep class com.vdhsn.saff.launcher.AssistantTools { *; }

# Showkase loads its generated provider by name when opening the catalog.
-keep class com.vdhsn.saff.designsystem.SaffronShowkaseRootCodegen {
    public <init>();
}
