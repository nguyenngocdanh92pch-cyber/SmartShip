import { describe, it, expect, beforeAll, afterEach, afterAll, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { API_BASE_URL } from '../services/api';
import { setSession } from '../services/authStorage';
import CustomerManagement from '../pages/CustomerManagement';
import DriverManagement from '../pages/DriverManagement';
import ShipmentManagement from '../pages/ShipmentManagement';
import PromotionManagement from '../pages/PromotionManagement';
import SystemSettings from '../pages/SystemSettings';
import AdvancedAnalytics from '../pages/AdvancedAnalytics';
import ChatbotKnowledge from '../pages/ChatbotKnowledge';

const server = setupServer();

beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
beforeEach(() => {
  setSession({
    token: 'admin-jwt-token',
    refreshToken: 'admin-refresh-token',
    user: { id: 1, role: 'ADMIN', fullName: 'Admin' },
  });
});
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

describe('Admin Pages API Contract Tests', () => {
  it('CustomerManagement unwraps Spring Page, loads sender history, and locks account via API', async () => {
    let lockCalled = false;
    server.use(
      http.get(`${API_BASE_URL}/users/customers`, ({ request }) => {
        expect(request.headers.get('authorization')).toBe('Bearer admin-jwt-token');
        return HttpResponse.json({
          content: [
            {
              userId: 102,
              fullName: 'Nguyen Van A',
              phone: '0902000001',
              tier: 'DIAMOND',
              rewardPoints: 25000,
              totalOrders: 42,
              status: 'ACTIVE',
              defaultAddress: 'Q1, TP.HCM',
            },
          ],
          totalElements: 1,
          totalPages: 1,
          number: 0,
          size: 20,
        });
      }),
      http.get(`${API_BASE_URL}/shipments/sender/102`, () =>
        HttpResponse.json([
          { id: 501, shippingCost: 45000, status: 'DELIVERED', createdAt: '2026-12-20T10:00:00' },
        ]),
      ),
      http.put(`${API_BASE_URL}/users/admin/drivers/102/lock`, () => {
        lockCalled = true;
        return HttpResponse.json({ message: 'Locked' });
      }),
    );

    const user = userEvent.setup();
    render(<CustomerManagement />);

    expect(await screen.findByText('Nguyen Van A')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /chi tiết/i }));
    expect(await screen.findByText('SH-501')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /khóa tài khoản/i }));
    await waitFor(() => expect(lockCalled).toBe(true));
  });

  it('DriverManagement unwraps Spring Page, parses vehicleInfo JSON, and approves driver', async () => {
    let approveCalled = false;
    server.use(
      http.get(`${API_BASE_URL}/users/drivers`, ({ request }) => {
        expect(request.headers.get('authorization')).toBe('Bearer admin-jwt-token');
        return HttpResponse.json({
          content: [
            {
              userId: 205,
              fullName: 'Tran Van Tai',
              phone: '0903000002',
              status: 'PENDING',
              totalOrders: 0,
              vehicleInfo: JSON.stringify({ make: 'Honda Winner', plate: '59C-123.45' }),
            },
          ],
          totalElements: 1,
          totalPages: 1,
          number: 0,
          size: 20,
        });
      }),
      http.put(`${API_BASE_URL}/users/admin/drivers/205/approve`, () => {
        approveCalled = true;
        return HttpResponse.json({ message: 'Approved' });
      }),
    );

    const user = userEvent.setup();
    render(<DriverManagement />);

    expect(await screen.findByText('Tran Van Tai')).toBeInTheDocument();
    expect(screen.getByText('Honda Winner')).toBeInTheDocument();
    expect(screen.getByText(/59C-123\.45/)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /duyệt hồ sơ/i }));
    await user.click(screen.getByRole('button', { name: /phê duyệt & kích hoạt/i }));
    await waitFor(() => expect(approveCalled).toBe(true));
  });

  it('DriverManagement rejects pending driver via PUT /users/admin/drivers/{id}/reject with reason', async () => {
    let rejectPayload = null;
    window.prompt.mockReturnValueOnce('Ảnh bằng lái bị mờ');
    server.use(
      http.get(`${API_BASE_URL}/users/drivers`, () =>
        HttpResponse.json({
          content: [
            {
              userId: 206,
              fullName: 'Le Van C',
              phone: '0903000009',
              status: 'PENDING',
              totalOrders: 0,
            },
          ],
          totalElements: 1,
          totalPages: 1,
          number: 0,
          size: 20,
        }),
      ),
      http.put(`${API_BASE_URL}/users/admin/drivers/206/reject`, async ({ request }) => {
        expect(request.headers.get('authorization')).toBe('Bearer admin-jwt-token');
        rejectPayload = await request.json();
        return HttpResponse.json({
          message: 'Đã từ chối hồ sơ tài xế.',
          status: 'REJECTED',
          reason: rejectPayload.reason,
        });
      }),
    );

    const user = userEvent.setup();
    render(<DriverManagement />);

    expect(await screen.findByText('Le Van C')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /duyệt hồ sơ/i }));
    await user.click(screen.getByRole('button', { name: /từ chối hồ sơ/i }));
    await waitFor(() =>
      expect(rejectPayload).toEqual({ reason: 'Ảnh bằng lái bị mờ' }),
    );
  });

  it('ShipmentManagement unwraps Spring Page and cancels shipment via PUT /shipments/cancel/{id}', async () => {
    let cancelCalled = false;
    server.use(
      http.get(`${API_BASE_URL}/shipments/list`, () =>
        HttpResponse.json({
          content: [
            {
              id: 777,
              senderId: 102,
              senderName: 'Nguyen Van A',
              driverId: null,
              pickupAddress: 'Quan 1',
              deliveryAddress: 'Quan 7',
              packageDescription: 'Tai lieu',
              packageValue: 200000,
              shippingCost: 35000,
              status: 'PENDING',
              vehicleType: 'MOTORBIKE',
              createdAt: new Date().toISOString(),
            },
          ],
          totalElements: 1,
          totalPages: 1,
          number: 0,
          size: 20,
        }),
      ),
      http.get(`${API_BASE_URL}/shipments/777`, () =>
        HttpResponse.json({
          id: 777,
          senderId: 102,
          senderName: 'Nguyen Van A',
          pickupAddress: 'Quan 1',
          deliveryAddress: 'Quan 7',
          packageDescription: 'Tai lieu',
          packageValue: 200000,
          shippingCost: 35000,
          status: 'PENDING',
          vehicleType: 'MOTORBIKE',
          createdAt: new Date().toISOString(),
        }),
      ),
      http.put(`${API_BASE_URL}/shipments/cancel/777`, () => {
        cancelCalled = true;
        return HttpResponse.json({ id: 777, status: 'CANCELLED' });
      }),
    );

    const user = userEvent.setup();
    render(<ShipmentManagement />);

    expect(await screen.findByText('SH-777')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /chi tiết/i }));
    await user.click(await screen.findByRole('button', { name: /hủy ép buộc/i }));
    await waitFor(() => expect(cancelCalled).toBe(true));
  });

  it('PromotionManagement routes /promotions/* through Gateway 8080 and supports DIAMOND_SENDERS', async () => {
    let sentPayload = null;
    server.use(
      http.get(`${API_BASE_URL}/promotions/history`, () => HttpResponse.json([])),
      http.get(`${API_BASE_URL}/shipments/vouchers`, () => HttpResponse.json([])),
      http.post(`${API_BASE_URL}/promotions/send`, async ({ request }) => {
        expect(request.headers.get('authorization')).toBe('Bearer admin-jwt-token');
        sentPayload = await request.json();
        return HttpResponse.json({ id: 1, ...sentPayload });
      }),
    );

    const user = userEvent.setup();
    render(<PromotionManagement />);

    await user.selectOptions(
      screen.getByLabelText(/nhóm đối tượng nhận tin/i),
      'DIAMOND_SENDERS',
    );
    await user.click(screen.getByRole('button', { name: /gửi thông báo ngay/i }));

    await waitFor(() => {
      expect(sentPayload).toMatchObject({ target: 'DIAMOND_SENDERS' });
      expect(sentPayload).not.toHaveProperty('attachedVoucherCode');
    });
  });

  it('SystemSettings sends only whitelisted snake_case keys and calls tier update endpoint once', async () => {
    const ALLOWED_KEYS = new Set([
      'base_fare',
      'min_fare',
      'price_per_km',
      'peak_hour_surcharge',
      'holiday_surcharge',
      'vehicle_motorbike',
      'vehicle_bike',
      'vehicle_van',
      'vehicle_truck',
      'vehicle_car',
    ]);

    let savedSettingsPayload = null;
    let tierUpdateCalls = 0;

    server.use(
      http.get(`${API_BASE_URL}/shipments/settings`, () =>
        HttpResponse.json({ base_fare: '15000', price_per_km: '10000' }),
      ),
      http.post(`${API_BASE_URL}/shipments/settings`, async ({ request }) => {
        savedSettingsPayload = await request.json();
        return HttpResponse.json({ message: 'Saved' });
      }),
      http.get(`${API_BASE_URL}/users/admin/tier-configs`, () =>
        HttpResponse.json([
          { id: 1, tierName: 'BRONZE', minPoints: 0 },
          { id: 2, tierName: 'SILVER', minPoints: 2500 },
        ]),
      ),
      http.put(`${API_BASE_URL}/users/admin/tier-configs/update`, () => {
        tierUpdateCalls += 1;
        return HttpResponse.json({ message: 'Updated' });
      }),
    );

    const user = userEvent.setup();
    render(<SystemSettings />);

    await user.click(screen.getByRole('button', { name: /lưu cấu hình vận hành/i }));
    await waitFor(() => expect(savedSettingsPayload).not.toBeNull());
    for (const key of Object.keys(savedSettingsPayload)) {
      expect(ALLOWED_KEYS.has(key)).toBe(true);
    }

    await user.click(screen.getByRole('button', { name: /quy tắc thăng hạng/i }));
    await user.click(await screen.findByRole('button', { name: /lưu quy tắc thăng hạng/i }));
    await waitFor(() => expect(tierUpdateCalls).toBe(1));
  });

  it('AdvancedAnalytics maps completedOrders, peakHoursChart, and vehicleDistribution safely', async () => {
    server.use(
      http.get(`${API_BASE_URL}/shipments/analytics`, () =>
        HttpResponse.json({
          totalRevenue: 4500000,
          completedOrders: 88,
          cancelledOrders: 4,
          cancelRate: 4.3,
          revenueChart: [{ date: '20/12', revenue: 500000 }],
          peakHoursChart: [{ hour: 11, orders: 14 }],
          vehicleDistribution: [{ name: 'MOTORBIKE', value: 70 }],
        }),
      ),
    );

    render(<AdvancedAnalytics />);
    expect(await screen.findByText('88')).toBeInTheDocument();
    expect(screen.getByText('4.3%')).toBeInTheDocument();
  });

  it('ChatbotKnowledge loads, creates, and deletes rules with Bearer JWT', async () => {
    let createdPayload = null;
    let deletedId = null;

    server.use(
      http.get(`${API_BASE_URL}/chatbot/knowledge`, ({ request }) => {
        expect(request.headers.get('authorization')).toBe('Bearer admin-jwt-token');
        return HttpResponse.json([
          { id: 10, title: 'Bảng giá', content: 'Xe máy 15.000đ' },
        ]);
      }),
      http.post(`${API_BASE_URL}/chatbot/knowledge`, async ({ request }) => {
        createdPayload = await request.json();
        return HttpResponse.json({ id: 11, ...createdPayload }, { status: 201 });
      }),
      http.delete(`${API_BASE_URL}/chatbot/knowledge/10`, () => {
        deletedId = 10;
        return HttpResponse.json({ message: 'Deleted' });
      }),
    );

    const user = userEvent.setup();
    render(<ChatbotKnowledge />);

    expect(await screen.findByText('Bảng giá')).toBeInTheDocument();

    await user.type(screen.getByLabelText(/tiêu đề quy định/i), 'Chính sách hủy');
    await user.type(screen.getByLabelText(/nội dung chi tiết/i), 'Miễn phí trước khi lấy hàng');
    await user.click(screen.getByRole('button', { name: /nạp vào ai/i }));
    await waitFor(() =>
      expect(createdPayload).toEqual({
        title: 'Chính sách hủy',
        content: 'Miễn phí trước khi lấy hàng',
      }),
    );

    await user.click(screen.getByLabelText(/xóa bảng giá/i));
    await waitFor(() => expect(deletedId).toBe(10));
  });
});
