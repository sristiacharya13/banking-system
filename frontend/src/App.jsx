import { useEffect, useState } from 'react';
import CustomerProfilePage from './CustomerProfilePage.jsx';
import AccountManagementPage from './AccountManagementPage.jsx';
import TransactionsPage from './TransactionsPage.jsx';
import BeneficiaryPage from './BeneficiaryPage.jsx';
import Cards from './Cards.jsx';

const csrfToken = () => document.cookie.match(/XSRF-TOKEN=([^;]+)/)?.[1];

export default function App() {
  const [me, setMe] = useState(undefined);
  const denied = window.location.search.includes('error');
  const [view, setView] = useState('home');

  useEffect(() => {
    fetch('/api/me')
      .then((res) => (res.ok ? res.json() : null))
      .then(setMe)
      .catch(() => setMe(null));
  }, []);

  async function logout() {
    const token = csrfToken();
    await fetch('/logout', { method: 'POST', headers: { 'X-XSRF-TOKEN': token } });
    window.location.assign('/');
  }

  if (me === undefined) return <p>Loading...</p>;

  if (!me) {
    return (
      <main>
        {denied && <p>This account is not authorised.</p>}
        <a href="/oauth2/authorization/google">Sign in with Google</a>
      </main>
    );
  }

  const isAdmin = me.roles?.includes('ROLE_ADMIN');
  const isManager = me.roles?.includes('ROLE_MANAGER');
  const isManagerOrTeller = isManager || me.roles?.includes('ROLE_TELLER');
  const isCustomer = me.roles?.includes('ROLE_CUSTOMER');
  const canSeeCards = isCustomer || isManager;

  const navButton = (target, label) => (
    <button onClick={() => setView(target)} style={{ marginRight: '0.5rem' }}>{label}</button>
  );

  const nav = (
    <div style={{ marginBottom: '1rem' }}>
      {navButton('home', 'Home')}
      {navButton('transactions', 'Transactions')}
      {navButton('beneficiaries', 'Beneficiaries')}
      {canSeeCards && navButton('cards', 'Cards')}
      <button onClick={logout}>Logout</button>
    </div>
  );

  if (view === 'transactions') {
    return (
      <main>
        {nav}
        <TransactionsPage me={me} onLogout={logout} />
      </main>
    );
  }

  if (view === 'beneficiaries') {
    return (
      <main>
        {nav}
        <BeneficiaryPage me={me} onLogout={logout} />
      </main>
    );
  }

  if (view === 'cards' && canSeeCards) {
    return (
      <main>
        {nav}
        <Cards isCustomer={isCustomer} />
      </main>
    );
  }

  if (isAdmin) {
    return (
      <main>
        {nav}
        <AdminDashboard me={me} />
      </main>
    );
  }

  if (isManagerOrTeller) {
    return (
      <main>
        {nav}
        <AccountManagementPage me={me} onLogout={logout} />
      </main>
    );
  }

  if (isCustomer) {
    return (
      <main>
        {nav}
        <CustomerProfilePage me={me} onLogout={logout} />
      </main>
    );
  }

  return (
    <main>
      {nav}
      <h1>Welcome, {me.email}</h1>
      <p>Roles: {me.roles.join(', ')}</p>
    </main>
  );
}

function AdminDashboard({ me }) {
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState({ email: '', role: 'TELLER' });

  async function fetchUsers() {
    setLoading(true);
    try {
      const res = await fetch('/api/users');
      if (!res.ok) throw new Error('Failed to load users');
      setUsers(await res.json());
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    fetchUsers();
  }, []);

  async function createUser(e) {
    e.preventDefault();
    try {
      const res = await fetch('/api/users', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': csrfToken() },
        body: JSON.stringify(form),
      });
      if (!res.ok) throw new Error('Failed to create user');
      setShowForm(false);
      setForm({ email: '', role: 'TELLER' });
      fetchUsers();
    } catch (e) {
      setError(e.message);
    }
  }

  async function changeRole(id, role) {
    try {
      const res = await fetch(`/api/users/${id}/role`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': csrfToken() },
        body: JSON.stringify({ role }),
      });
      if (!res.ok) throw new Error('Failed to update role');
      fetchUsers();
    } catch (e) {
      setError(e.message);
    }
  }

  async function toggleEnabled(id, enabled) {
    try {
      const res = await fetch(`/api/users/${id}/enabled`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': csrfToken() },
        body: JSON.stringify({ enabled }),
      });
      if (!res.ok) throw new Error('Failed to update status');
      fetchUsers();
    } catch (e) {
      setError(e.message);
    }
  }

  return (
    <main>
      <h1>Admin Dashboard</h1>
      <p>Welcome, {me.email}</p>

      {error && <p style={{ color: 'red' }}>{error}</p>}

      <h2>User Management</h2>
      <button onClick={() => setShowForm(!showForm)}>
        {showForm ? 'Cancel' : 'Create Employee'}
      </button>

      {showForm && (
        <form onSubmit={createUser} style={{ marginTop: '1rem', marginBottom: '1rem' }}>
          <input type="email" placeholder="Google email" value={form.email}
            onChange={(e) => setForm({ ...form, email: e.target.value })} required />
          <select value={form.role} onChange={(e) => setForm({ ...form, role: e.target.value })}>
            <option value="TELLER">Teller</option>
            <option value="MANAGER">Manager</option>
          </select>
          <button type="submit">Create</button>
        </form>
      )}

      {loading ? (
        <p>Loading users...</p>
      ) : (
        <table style={{ width: '100%', borderCollapse: 'collapse', marginTop: '1rem' }}>
          <thead>
            <tr><th>Email</th><th>Role</th><th>Status</th><th>Actions</th></tr>
          </thead>
          <tbody>
            {users.map((u) => (
              <tr key={u.id}>
                <td>{u.email}</td>
                <td>{u.role}</td>
                <td>{u.enabled ? 'Enabled' : 'Disabled'}</td>
                <td>
                  {u.role !== 'ADMIN' && u.role !== 'CUSTOMER' && (
                    <select value={u.role} onChange={(e) => changeRole(u.id, e.target.value)}>
                      <option value="TELLER">Teller</option>
                      <option value="MANAGER">Manager</option>
                    </select>
                  )}
                  <button onClick={() => toggleEnabled(u.id, !u.enabled)}>
                    {u.enabled ? 'Disable' : 'Enable'}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </main>
  );
}