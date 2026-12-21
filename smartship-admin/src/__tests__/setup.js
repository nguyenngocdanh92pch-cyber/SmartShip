import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach, vi } from 'vitest';

class ResizeObserverMock {
  observe() {}
  unobserve() {}
  disconnect() {}
}

globalThis.ResizeObserver = ResizeObserverMock;
window.alert = vi.fn();
window.confirm = vi.fn(() => true);
window.prompt = vi.fn(() => '');

afterEach(() => {
  cleanup();
  localStorage.clear();
  vi.clearAllMocks();
});
