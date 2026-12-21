import { describe, it, expect, beforeAll, afterEach, afterAll, vi } from 'vitest';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import api, { API_BASE_URL, AUTH_EXPIRED_EVENT, unwrapPage } from '../services/api';
import {
  setSession,
  getAccessToken,
  getRefreshToken,
} from '../services/authStorage';

const server = setupServer();

beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

describe('api client & interceptors', () => {
  it('attaches Authorization Bearer header on protected endpoints', async () => {
    setSession({
      token: 'valid-jwt-token',
      refreshToken: 'valid-refresh',
      user: { id: 1, role: 'ADMIN' },
    });

    let capturedAuth = null;
    server.use(
      http.get(`${API_BASE_URL}/users/dashboard-stats`, ({ request }) => {
        capturedAuth = request.headers.get('authorization');
        return HttpResponse.json({ activeDrivers: 5, totalCustomers: 20 });
      }),
    );

    const res = await api.get('/users/dashboard-stats');
    expect(res.data).toEqual({ activeDrivers: 5, totalCustomers: 20 });
    expect(capturedAuth).toBe('Bearer valid-jwt-token');
  });

  it('refreshes expired token once for concurrent 401 requests and retries both', async () => {
    setSession({
      token: 'expired-token',
      refreshToken: 'refresh-1',
      user: { id: 1, role: 'ADMIN' },
    });

    let refreshCallCount = 0;
    server.use(
      http.post(`${API_BASE_URL}/auth/refresh`, async ({ request }) => {
        refreshCallCount += 1;
        const body = await request.json();
        expect(body.refreshToken).toBe('refresh-1');
        return HttpResponse.json({
          token: 'fresh-token',
          refreshToken: 'refresh-2',
          id: 1,
          role: 'ADMIN',
        });
      }),
      http.get(`${API_BASE_URL}/users/dashboard-stats`, ({ request }) => {
        if (request.headers.get('authorization') === 'Bearer fresh-token') {
          return HttpResponse.json({ activeDrivers: 9, totalCustomers: 30 });
        }
        return HttpResponse.json({ error: 'INVALID_TOKEN' }, { status: 401 });
      }),
      http.get(`${API_BASE_URL}/shipments/admin/dashboard-stats`, ({ request }) => {
        if (request.headers.get('authorization') === 'Bearer fresh-token') {
          return HttpResponse.json({ ordersToday: 12, revenueToday: 500000 });
        }
        return HttpResponse.json({ error: 'INVALID_TOKEN' }, { status: 401 });
      }),
    );

    const [r1, r2] = await Promise.all([
      api.get('/users/dashboard-stats'),
      api.get('/shipments/admin/dashboard-stats'),
    ]);

    expect(refreshCallCount).toBe(1);
    expect(r1.data.activeDrivers).toBe(9);
    expect(r2.data.ordersToday).toBe(12);
    expect(getAccessToken()).toBe('fresh-token');
    expect(getRefreshToken()).toBe('refresh-2');
  });

  it('clears session and dispatches auth-expired event when refresh fails', async () => {
    setSession({
      token: 'expired-token',
      refreshToken: 'revoked-refresh',
      user: { id: 1, role: 'ADMIN' },
    });

    const expiredListener = vi.fn();
    window.addEventListener(AUTH_EXPIRED_EVENT, expiredListener);

    server.use(
      http.get(`${API_BASE_URL}/users/dashboard-stats`, () =>
        HttpResponse.json({ error: 'INVALID_TOKEN' }, { status: 401 }),
      ),
      http.post(`${API_BASE_URL}/auth/refresh`, () =>
        HttpResponse.json({ error: 'TOKEN_REVOKED' }, { status: 401 }),
      ),
    );

    await expect(api.get('/users/dashboard-stats')).rejects.toThrow();
    expect(getAccessToken()).toBeNull();
    expect(getRefreshToken()).toBeNull();
    expect(expiredListener).toHaveBeenCalledTimes(1);

    window.removeEventListener(AUTH_EXPIRED_EVENT, expiredListener);
  });

  it('unwrapPage handles Spring Page, plain arrays, and null safely', () => {
    expect(
      unwrapPage({ content: [{ id: 1 }], totalElements: 10, totalPages: 2, number: 0, size: 5 }),
    ).toEqual({
      content: [{ id: 1 }],
      totalElements: 10,
      totalPages: 2,
      page: 0,
      size: 5,
    });
    expect(unwrapPage([{ id: 2 }]).content).toEqual([{ id: 2 }]);
    expect(unwrapPage(null).content).toEqual([]);
  });
});
