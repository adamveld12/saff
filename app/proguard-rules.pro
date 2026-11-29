# Room and Compose ship their own consumer rules; add app-specific keeps here if R8 breaks something.

# ML Kit creates its component registrars by reflection from manifest meta-data. The keep rule that ships with
# firebase-components keeps the class but not its constructor, so R8 strips it: no components get registered,
# and the GenAI client fails with a NullPointerException (no SharedPrefManager).
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    public <init>();
    public java.util.List getComponents();
}
