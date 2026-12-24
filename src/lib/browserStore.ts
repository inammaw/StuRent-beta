// Preferences and navigation history are optional, even in restricted browsers.
export function browserStore(kind: "localStorage" | "sessionStorage") {
  return {
    getItem(key: string) {
      try {
        return window[kind].getItem(key);
      } catch {
        return null;
      }
    },
    setItem(key: string, value: string) {
      try {
        window[kind].setItem(key, value);
        return true;
      } catch {
        return false;
      }
    },
    removeItem(key: string) {
      try {
        window[kind].removeItem(key);
      } catch {
        // Storage may be disabled by the browser.
      }
    },
  };
}
