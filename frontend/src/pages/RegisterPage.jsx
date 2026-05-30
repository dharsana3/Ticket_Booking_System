import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';
import { useToast } from '../context/ToastContext.jsx';
import { extractErrorMessage } from '../api/client.js';

export default function RegisterPage() {
  const [form, setForm] = useState({
    username: '', email: '', password: '', fullName: '', phoneNumber: '',
  });
  const [loading, setLoading] = useState(false);
  const { register } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();

  const onChange = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      await register(form);
      toast.success(`Welcome, ${form.username}!`);
      navigate('/events', { replace: true });
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="container" style={{ maxWidth: 480, marginTop: 60 }}>
      <div className="card">
        <h1>Create your account</h1>
        <p className="muted" style={{ marginBottom: 24 }}>
          You'll get the USER role by default. Admin accounts must be provisioned manually.
        </p>
        <form onSubmit={submit} className="col">
          <label>
            <span className="muted" style={{ fontSize: 13 }}>Username</span>
            <input value={form.username} onChange={onChange('username')}
                   required minLength={3} maxLength={64} autoFocus />
          </label>
          <label>
            <span className="muted" style={{ fontSize: 13 }}>Email</span>
            <input type="email" value={form.email} onChange={onChange('email')} required />
          </label>
          <label>
            <span className="muted" style={{ fontSize: 13 }}>Password</span>
            <input type="password" value={form.password} onChange={onChange('password')}
                   required minLength={8} />
          </label>
          <label>
            <span className="muted" style={{ fontSize: 13 }}>Full name (optional)</span>
            <input value={form.fullName} onChange={onChange('fullName')} />
          </label>
          <label>
            <span className="muted" style={{ fontSize: 13 }}>Phone (optional)</span>
            <input value={form.phoneNumber} onChange={onChange('phoneNumber')} />
          </label>
          <button type="submit" disabled={loading}>
            {loading ? 'Creating account…' : 'Create account'}
          </button>
        </form>
        <p style={{ marginTop: 16 }} className="muted">
          Already have an account? <Link to="/login">Sign in</Link>
        </p>
      </div>
    </div>
  );
}
