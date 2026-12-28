// @vitest-environment node
import { describe, expect, it, vi, beforeEach, afterEach } from "vitest";

const alertMock = vi.fn();
const actionSheetMock = vi.fn();

vi.mock("react-native", () => ({
  Platform: { OS: "android" as const },
  Alert: { alert: (...args: unknown[]) => alertMock(...args) },
  ActionSheetIOS: {
    showActionSheetWithOptions: (...args: unknown[]) => actionSheetMock(...args),
  },
}));

describe("showActionSheetWithOptions on Android", () => {
  beforeEach(() => {
    alertMock.mockClear();
    actionSheetMock.mockClear();
  });

  afterEach(() => {
    vi.resetModules();
  });

  it("maps option indices through Alert buttons", async () => {
    const { showActionSheetWithOptions } = await import("./action-sheet");
    const callback = vi.fn();

    showActionSheetWithOptions(
      {
        options: ["Cancel", "Mark read", "Delete"],
        cancelButtonIndex: 0,
        destructiveButtonIndex: 2,
        title: "Inbox",
      },
      callback,
    );

    expect(actionSheetMock).not.toHaveBeenCalled();
    expect(alertMock).toHaveBeenCalledTimes(1);
    const [, , buttons] = alertMock.mock.calls[0] as [
      string,
      string,
      { text: string; style: string; onPress: () => void }[],
    ];
    expect(buttons[0].style).toBe("cancel");
    expect(buttons[2].style).toBe("destructive");
    buttons[2].onPress();
    expect(callback).toHaveBeenCalledWith(2);
  });
});