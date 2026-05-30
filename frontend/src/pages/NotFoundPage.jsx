import { Link } from 'react-router-dom';

export default function NotFoundPage() {
  return (
    <div className="container" style={{ marginTop: 80 }}>
      <div className="card center">
        <h1>404</h1>
        <p className="muted">This page does not exist.</p>
        <Link to="/events"><button style={{ marginTop: 12 }}>Back to events</button></Link>
      </div>
    </div>
  );
}
