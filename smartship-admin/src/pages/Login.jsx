import { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { extractApiError } from '../services/api';

const VN_PHONE_REGEX = /^0[35789][0-9]{8}$/;

export default function Login() {
  const [phone, setPhone] = useState('');
  const [password, setPassword] = useState('');
  const [errorMsg, setErrorMsg] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  const { isAuthenticated, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  if (isAuthenticated) {
    return <Navigate to="/" replace />;
  }

  const handleLogin = async (e) => {
    e.preventDefault();
    setErrorMsg('');

    const trimmedPhone = phone.trim();
    if (!VN_PHONE_REGEX.test(trimmedPhone)) {
      setErrorMsg('Số điện thoại phải gồm 10 chữ số (bắt đầu bằng 03, 05, 07, 08, 09).');
      return;
    }
    if (!password) {
      setErrorMsg('Vui lòng nhập mật khẩu.');
      return;
    }

    setIsSubmitting(true);
    try {
      await login(trimmedPhone, password);
      const target = location.state?.from?.pathname || '/';
      navigate(target, { replace: true });
    } catch (error) {
      setErrorMsg(
        extractApiError(
          error,
          'Đăng nhập thất bại! Vui lòng kiểm tra lại số điện thoại hoặc mật khẩu.',
        ),
      );
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div style={styles.container}>
      <div style={styles.card}>
        <h2 style={styles.title}>SmartShip Admin</h2>
        <p style={styles.subtitle}>Đăng nhập hệ thống quản trị</p>

        {errorMsg && (
          <div role="alert" style={styles.errorBox}>
            {errorMsg}
          </div>
        )}

        <form onSubmit={handleLogin} style={styles.form} noValidate>
          <div style={styles.inputGroup}>
            <label htmlFor="admin-phone" style={styles.label}>
              Số điện thoại
            </label>
            <input
              id="admin-phone"
              type="tel"
              placeholder="Nhập số điện thoại..."
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              style={styles.input}
              autoComplete="username"
              required
            />
          </div>

          <div style={styles.inputGroup}>
            <label htmlFor="admin-password" style={styles.label}>
              Mật khẩu
            </label>
            <input
              id="admin-password"
              type="password"
              placeholder="Nhập mật khẩu..."
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              style={styles.input}
              autoComplete="current-password"
              required
            />
          </div>

          <button type="submit" style={styles.button} disabled={isSubmitting}>
            {isSubmitting ? 'ĐANG ĐĂNG NHẬP...' : 'ĐĂNG NHẬP'}
          </button>
        </form>
      </div>
    </div>
  );
}

const styles = {
  container: {
    display: 'flex',
    justifyContent: 'center',
    alignItems: 'center',
    height: '100vh',
    backgroundColor: '#F7FAFC',
  },
  card: {
    backgroundColor: 'white',
    padding: '40px',
    borderRadius: '10px',
    boxShadow: '0 4px 12px rgba(0,0,0,0.1)',
    width: '360px',
    textAlign: 'center',
  },
  title: { color: '#1E88E5', marginBottom: '5px', fontSize: '24px' },
  subtitle: { color: 'gray', marginBottom: '24px', fontSize: '14px' },
  errorBox: {
    backgroundColor: '#FFF5F5',
    color: '#C53030',
    border: '1px solid #FEB2B2',
    borderRadius: '6px',
    padding: '10px 12px',
    marginBottom: '16px',
    fontSize: '13px',
    textAlign: 'left',
  },
  form: { display: 'flex', flexDirection: 'column', gap: '15px' },
  inputGroup: { textAlign: 'left' },
  label: {
    display: 'block',
    marginBottom: '5px',
    fontSize: '14px',
    fontWeight: 'bold',
  },
  input: {
    width: '100%',
    padding: '10px',
    boxSizing: 'border-box',
    borderRadius: '5px',
    border: '1px solid #ccc',
    fontSize: '14px',
  },
  button: {
    backgroundColor: '#1E88E5',
    color: 'white',
    padding: '12px',
    border: 'none',
    borderRadius: '5px',
    cursor: 'pointer',
    fontSize: '16px',
    fontWeight: 'bold',
    marginTop: '10px',
  },
};
