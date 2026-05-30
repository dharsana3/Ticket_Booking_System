import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';
import { useToast } from '../context/ToastContext.jsx';
import { extractErrorMessage } from '../api/client.js';

export default function LoginPage() {
  const [usernameOrEmail, setUsernameOrEmail] = useState('demo');
  const [password, setPassword] = useState('demo1234');
  const [loading, setLoading] = useState(false);
  const { login } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const location = useLocation();
  const redirectTo = location.state?.from?.pathname || '/events';

  const submit = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      await login(usernameOrEmail, password);
      toast.success('Welcome back!');
      navigate(redirectTo, { replace: true });
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="container" style={{ maxWidth: 440, marginTop: 60 }}>
      <div className="card">
        <h1>Sign in</h1>
        <p className="muted" style={{ marginBottom: 24 }}>
          Use <code>admin / admin123</code> or <code>demo / demo1234</code> for the seeded accounts.
        </p>
        <form onSubmit={submit} className="col">
          <label>
            <span className="muted" style={{ fontSize: 13 }}>Username or email</span>
            <input value={usernameOrEmail} onChange={(e) => setUsernameOrEmail(e.target.value)}
                   autoFocus required />
          </label>
          <label>
            <span className="muted" style={{ fontSize: 13 }}>Password</span>
            <input type="password" value={password}
                   onChange={(e) => setPassword(e.target.value)} required />
          </label>
          <button type="submit" disabled={loading}>
            {loading ? 'Signing in…' : 'Sign in'}
          </button>
        </form>
        <p style={{ marginTop: 16 }} className="muted">
          New here? <Link to="/register">Create an account</Link>
        </p>
      </div>
    </div>
  );
}
