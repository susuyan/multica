/**
 * Hook for wiring an iOS native `UISearchController` (via react-native-screens
 * `headerSearchBarOptions`) into a route. On Android, renders
 * `PickerSearchHeader` in the route instead.
 *
 * Used by every search-enabled picker route on mobile (issue/project/label/
 * lead). Pair with `useScrollToTopOnChange` in the body to reset the list
 * scroll position when the filter changes.
 */
import { useLayoutEffect, useState, type JSX } from "react";
import { Platform } from "react-native";
import { useNavigation } from "expo-router";
import type { NativeSyntheticEvent, TextInputFocusEventData } from "react-native";
import { PickerSearchHeader } from "@/components/picker/picker-search-header";

export function useNativeSearchBar(
  placeholder: string,
  options?: { autoFocus?: boolean },
): { query: string; SearchHeader: () => JSX.Element | null } {
  const navigation = useNavigation();
  const [query, setQuery] = useState("");
  const autoFocus = options?.autoFocus;

  useLayoutEffect(() => {
    if (Platform.OS !== "ios") {
      navigation.setOptions({ headerSearchBarOptions: undefined });
      return;
    }
    navigation.setOptions({
      headerSearchBarOptions: {
        placeholder,
        autoCapitalize: "none",
        hideWhenScrolling: false,
        autoFocus,
        onChangeText: (e: NativeSyntheticEvent<TextInputFocusEventData>) =>
          setQuery(e.nativeEvent.text),
        onCancelButtonPress: () => setQuery(""),
      },
    });
  }, [navigation, placeholder, autoFocus]);

  const SearchHeader = () =>
    Platform.OS === "android" ? (
      <PickerSearchHeader
        value={query}
        onChangeText={setQuery}
        placeholder={placeholder}
        autoFocus={autoFocus}
      />
    ) : null;

  return { query, SearchHeader };
}