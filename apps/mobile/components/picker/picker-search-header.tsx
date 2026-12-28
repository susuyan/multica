/**
 * Android picker search row — iOS pickers use `headerSearchBarOptions`
 * instead. Matches the workspace search modal input styling.
 */
import { TextInput, View } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { MOBILE_PLACEHOLDER_COLOR } from "@/components/ui/input-tokens";
import { useColorScheme } from "@/lib/use-color-scheme";
import { THEME } from "@/lib/theme";

type Props = {
  value: string;
  onChangeText: (text: string) => void;
  placeholder: string;
  autoFocus?: boolean;
};

export function PickerSearchHeader({
  value,
  onChangeText,
  placeholder,
  autoFocus,
}: Props) {
  const { colorScheme } = useColorScheme();
  const theme = THEME[colorScheme ?? "light"];

  return (
    <View className="flex-row items-center gap-3 border-b border-border px-4 py-2">
      <Ionicons name="search" size={20} color={theme.mutedForeground} />
      <TextInput
        value={value}
        onChangeText={onChangeText}
        placeholder={placeholder}
        placeholderTextColor={MOBILE_PLACEHOLDER_COLOR}
        autoFocus={autoFocus}
        autoCorrect={false}
        autoCapitalize="none"
        returnKeyType="search"
        className="flex-1 text-base text-foreground"
        style={{ fontSize: 16, includeFontPadding: false, textAlignVertical: "center" }}
      />
    </View>
  );
}