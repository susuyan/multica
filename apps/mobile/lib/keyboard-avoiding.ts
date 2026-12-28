import { Platform } from "react-native";

/** Shared KeyboardAvoidingView behavior once Android is in the edit/run loop. */
export function keyboardAvoidingBehavior(): "padding" | undefined {
  return Platform.OS === "ios" || Platform.OS === "android" ? "padding" : undefined;
}