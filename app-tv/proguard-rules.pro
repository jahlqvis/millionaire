# Gson reflection is used to serialize SavedGame snapshots. Keep the model classes,
# their fields and generic signatures so saved games survive minification.
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod

-keep class se.yourcompany.miljonaren.domain.model.** { *; }
-keep class se.yourcompany.miljonaren.domain.usecase.LifelineAdvice { *; }
-keep class se.yourcompany.miljonaren.tv.game.SavedGame { *; }
-keep class se.yourcompany.miljonaren.tv.game.SavedGameStats { *; }
-keep class se.yourcompany.miljonaren.tv.game.QuestionOutcome { *; }

-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
