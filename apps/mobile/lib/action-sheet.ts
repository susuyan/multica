/**
 * Cross-platform action sheet. iOS uses `ActionSheetIOS`; Android uses
 * `Alert` with the same option indices so callers stay index-based.
 */
import { ActionSheetIOS, Alert, Platform } from "react-native";

export type ActionSheetConfig = {
  options: string[];
  cancelButtonIndex?: number;
  destructiveButtonIndex?: number | number[];
  title?: string;
  message?: string;
  anchor?: number;
  tintColor?: string;
  disabledButtonIndices?: number[];
  userInterfaceStyle?: "light" | "dark";
};

export function showActionSheetWithOptions(
  config: ActionSheetConfig,
  callback: (buttonIndex: number) => void,
): void {
  if (Platform.OS === "ios") {
    ActionSheetIOS.showActionSheetWithOptions(config, callback);
    return;
  }

  const {
    options,
    cancelButtonIndex,
    destructiveButtonIndex,
    title,
    message,
  } = config;

  const destructiveSet = new Set<number>();
  if (typeof destructiveButtonIndex === "number") {
    destructiveSet.add(destructiveButtonIndex);
  } else if (Array.isArray(destructiveButtonIndex)) {
    for (const i of destructiveButtonIndex) destructiveSet.add(i);
  }

  const buttons = options.map((text, index) => {
    const style =
      cancelButtonIndex === index
        ? "cancel"
        : destructiveSet.has(index)
          ? "destructive"
          : "default";
    return {
      text,
      style: style as "default" | "cancel" | "destructive",
      onPress: () => callback(index),
    };
  });

  Alert.alert(title ?? "", message, buttons, {
    cancelable: true,
    onDismiss: () => {
      if (cancelButtonIndex !== undefined) callback(cancelButtonIndex);
    },
  });
}