const {
  AndroidConfig,
  withAndroidColors,
  withAndroidStyles,
} = require("@expo/config-plugins");

/**
 * Native Material dialogs — the date and time pickers — take their accent from
 * the Android theme, not from React Native styles. Without this they render in
 * the default teal while the rest of the app is Indigo.
 */
const ACCENT = "#40468F";
const COLOR_NAME = "remnaAccent";
const DIALOG_STYLE = "RemnaPickerDialog";

module.exports = function withAndroidAccent(config) {
  const withColor = withAndroidColors(config, (modConfig) => {
    modConfig.modResults = AndroidConfig.Colors.assignColorValue(
      modConfig.modResults,
      { name: COLOR_NAME, value: ACCENT },
    );
    return modConfig;
  });

  return withAndroidStyles(withColor, (modConfig) => {
    const parent = AndroidConfig.Styles.getAppThemeLightNoActionBarGroup();
    const styles = modConfig.modResults.resources.style ?? [];

    // A framework DatePickerDialog built with themeResId 0 resolves its colours
    // from android:datePickerDialogTheme, not from the activity theme, so the
    // dialog needs a style of its own.
    if (!styles.some((style) => style.$.name === DIALOG_STYLE)) {
      styles.push({
        $: { name: DIALOG_STYLE, parent: "Theme.AppCompat.Light.Dialog" },
        item: [
          { _: `@color/${COLOR_NAME}`, $: { name: "colorAccent" } },
          { _: `@color/${COLOR_NAME}`, $: { name: "android:colorAccent" } },
        ],
      });
      modConfig.modResults.resources.style = styles;
    }

    for (const name of [
      "android:datePickerDialogTheme",
      "android:timePickerDialogTheme",
    ]) {
      modConfig.modResults = AndroidConfig.Styles.assignStylesValue(
        modConfig.modResults,
        { add: true, parent, name, value: `@style/${DIALOG_STYLE}` },
      );
    }

    // AppCompat reads colorAccent; the framework date/time dialogs read the
    // android: namespaced attributes, so both have to be set.
    for (const name of [
      "colorAccent",
      "colorPrimary",
      "android:colorAccent",
      "android:colorPrimary",
    ]) {
      modConfig.modResults = AndroidConfig.Styles.assignStylesValue(
        modConfig.modResults,
        { add: true, parent, name, value: `@color/${COLOR_NAME}` },
      );
    }
    return modConfig;
  });
};
