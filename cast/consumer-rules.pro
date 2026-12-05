# Consumer ProGuard rules for :cast
-keep class com.scoredeck.cast.ScoreDeckCastOptionsProvider { *; }
-keep class com.scoredeck.cast.CastTaskRemovalService { *; }
-keep,includedescriptorclasses class com.scoredeck.cast.CastSnapshotMessage** { *; }
-keep,includedescriptorclasses class com.scoredeck.cast.CastReadyMessage** { *; }
-keep,includedescriptorclasses class com.scoredeck.cast.CastSnapshotRequestMessage** { *; }
-keep,includedescriptorclasses class com.scoredeck.cast.CastDiagnosticMessage** { *; }
