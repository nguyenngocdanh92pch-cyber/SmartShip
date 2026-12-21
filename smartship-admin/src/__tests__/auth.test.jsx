import { describe, it, expect, beforeAll, afterEach, afterAll } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { AuthProvider } from '../context/AuthContext';
import { AppRoutes } from '../App';
import { API_BASE_URL } from '../services/api';
import { getAccessToken, setSession } from '../services/authStorage';

const server = setupServer();

beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

function renderApp(initialEntries = ['/']) {
  return render(
    <AuthProvider>
      <MemoryRouter initialEntries={initialEntries}>
        <AppRoutes />
      </MemoryRouter>
    </AuthProvider>,
  );
}

describe('Admin authentication & ProtectedRoute', () => {
  it('redirects unauthenticated users from protected route to /login', async () => {
    renderApp(['/drivers']);
    expect(await screen.findByText('SmartShip Admin')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /đăng nhập/i })).toBeInTheDocument();
  });

  it('rejects non-ADMIN role on login and revokes the issued token', async () => {
    let logoutCalled = false;
    server.use(
      http.post(`${API_BASE_URL}/auth/login`, async ({ request }) => {
        const body = await request.json();
        expect(body).toEqual({
          phoneNumber: '0901234567',
          password: 'Password@123',
        });
        return HttpResponse.json({
          token: 'sender-jwt',
          refreshToken: 'sender-refresh',
          role: 'SENDER',
          id: 102,
          fullName: 'Sender User',
        });
      }),
      http.post(`${API_BASE_URL}/auth/logout`, () => {
        logoutCalled = true;
        return HttpResponse.json({ message: 'Đăng xuất thành công!' });
      }),
    );

    const user = userEvent.setup();
    renderApp(['/login']);

    await user.type(screen.getByLabelText(/số điện thoại/i), '0901234567');
    await user.type(screen.getByLabelText(/mật khẩu/i), 'Password@123');
    await user.click(screen.getByRole('button', { name: /đăng nhập/i }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      /không có quyền Quản trị viên/i,
    );
    expect(logoutCalled).toBe(true);
    expect(getAccessToken()).toBeNull();
  });

  it('logs in ADMIN with phoneNumber field, enters dashboard, and logs out via POST /auth/logout', async () => {
    let logoutBody = null;
    server.use(
      http.post(`${API_BASE_URL}/auth/login`, () =>
        HttpResponse.json({
          token: 'admin-jwt',
          refreshToken: 'admin-refresh',
          role: 'ADMIN',
          id: 1,
          fullName: 'Super Admin',
          phoneNumber: '0909999999',
        }),
      ),
      http.get(`${API_BASE_URL}/users/dashboard-stats`, () =>
        HttpResponse.json({ activeDrivers: 7, totalCustomers: 50 }),
      ),
      http.get(`${API_BASE_URL}/shipments/admin/dashboard-stats`, () =>
        HttpResponse.json({
          ordersToday: 15,
          orderGrowth: 12.5,
          revenueToday: 1250000,
          revenueGrowth: 8.2,
          hourlyChart: [{ hour: 10, count: 5 }],
          recentActivities: [
            { id: 99, status: 'PENDING', message: 'Đơn hàng #SH-99 mới', time: '2026-12-21T06:00:00' },
          ],
        }),
      ),
      http.post(`${API_BASE_URL}/auth/logout`, async ({ request }) => {
        logoutBody = await request.json();
        return HttpResponse.json({ message: 'Đăng xuất thành công!' });
      }),
    );

    const user = userEvent.setup();
    renderApp(['/login']);

    await user.type(screen.getByLabelText(/số điện thoại/i), '0909999999');
    await user.type(screen.getByLabelText(/mật khẩu/i), 'Admin@123');
    await user.click(screen.getByRole('button', { name: /đăng nhập/i }));

    expect(await screen.findByText(/Tổng quan Hệ thống/i)).toBeInTheDocument();
    expect(await screen.findByText('Đơn hàng #SH-99 mới')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /đăng xuất/i }));

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /đăng nhập/i })).toBeInTheDocument();
    });
    expect(logoutBody).toEqual({ refreshToken: 'admin-refresh' });
    expect(getAccessToken()).toBeNull();
  });

  it('allows direct access to dashboard when valid ADMIN session exists', async () => {
    setSession({
      token: 'admin-jwt',
      refreshToken: 'admin-refresh',
      user: { id: 1, role: 'ADMIN', fullName: 'Admin' },
    });
    server.use(
      http.get(`${API_BASE_URL}/users/dashboard-stats`, () =>
        HttpResponse.json({ activeDrivers: 3, totalCustomers: 10 }),
      ),
      http.get(`${API_BASE_URL}/shipments/admin/dashboard-stats`, () =>
        HttpResponse.json({
          ordersToday: 4,
          orderGrowth: 0,
          revenueToday: 100000,
          revenueGrowth: 0,
          hourlyChart: [],
          recentActivities: [],
        }),
      ),
    );

    renderApp(['/']);
    expect(await screen.findByText(/Tổng quan Hệ thống/i)).toBeInTheDocument();
  });
});
