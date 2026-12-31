import { useEffect, useState } from 'react';
import CustomerProfilePage from './CustomerProfilePage.jsx';
import AccountManagementPage from './AccountManagementPage.jsx';
import TransactionsPage from './TransactionsPage.jsx';
import BeneficiaryPage from './BeneficiaryPage.jsx';
import Cards from './Cards.jsx';
import SignInPage from './SignInPage.jsx';
import DashboardLayout from './DashboardLayout.jsx';
import CustomerHome from './CustomerHome.jsx';
import { Panel, Badge, gradient } from './ui.jsx';
//import TransferPage from './TransferPage.jsx';
import TransferPage from './Transfers.jsx';
import ChatBot from './ChatBot.jsx';

const csrfToken = () => document.cookie.match(/XSRF-TOKEN=([^;]+)/)?.[1];

export default function App() {
  const [me, setMe] = useState(undefined);
  const denied = window.location.search.includes('error');
  const [view, setView] = useState('home');
  const [refresh, setRefresh] = useState(0);

  useEffect(() => {
    fetch('/api/me')
      .then((res) => (res.ok ? res.json() : null))
      .then(setMe)
      .catch(() => setMe(null));
  }, []);

  async function logout() {
    await fetch('/logout', { method: 'POST', headers: { 'X-XSRF-TOKEN': csrfToken() } });
    window.location.assign('/');
  }

  if (me === undefined) return <p className="p-8">Loading...</p>;
  if (!me) return <SignInPage denied={denied} />;

  const has = (role) => me.roles?.includes(`ROLE_${role}`);
  const isAdmin = has('ADMIN');
  const isManager = has('MANAGER');
  const isTeller = has('TELLER');
  const isCustomer = has('CUSTOMER');
  const userName = me.name || me.email.split('@')[0];
  const role = isAdmin ? 'Administrator' : isManager ? 'Manager' : isTeller ? 'Teller' : 'Customer';

  const items = [
    { view: 'home', label: 'Home' },
    isCustomer && { view: 'profile', label: 'Profile' },
    isCustomer && { view: 'transfer', label: 'Transfer' },
    !isAdmin && { view: 'transactions', label: 'Transactions' },
    !isAdmin && { view: 'beneficiaries', label: 'Beneficiaries' },
    (isCustomer || isManager) && { view: 'cards', label: 'Cards' },
  ].filter(Boolean);

  // existing pages sit inside a white panel until each one is restyled
  const page = (content) => (
    <Panel><div className="page">{content}</div></Panel>
  );

  function content() {
    if (view === 'profile') return <CustomerProfilePage />;
    if (view === 'transfer' && isCustomer) return <TransferPage />;
    if (view === 'transactions') return page(<TransactionsPage me={me} mode="details" />);
    if (view === 'beneficiaries') return page(<BeneficiaryPage me={me} mode="full" />);
    //if (view === 'cards') return page(<Cards isCustomer={isCustomer} />);
    if (view === 'cards') return <Cards isCustomer={isCustomer} userName={userName} />;
    if (isAdmin) return <AdminDashboard />;
    if (isManager || isTeller) return page(<AccountManagementPage me={me} />);
    if (isCustomer) return <CustomerHome userName={userName} me={me} onNavigate={setView} />;
    return <Panel>No role has been assigned to {me.email}.</Panel>;
  }

  return (
    <DashboardLayout items={items} view={view} onNavigate={setView}
      userName={userName} role={role} onSignOut={logout}>
      <div key={refresh}>{content()}</div>
      {isCustomer && <ChatBot onDone={() => setRefresh((n) => n + 1)} />}
    </DashboardLayout>
  );
}

function AdminDashboard() {
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState({ email: '', role: 'TELLER' });

  async function fetchUsers() {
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

  useEffect(() => { fetchUsers(); }, []);

  async function send(url, method, body, failure) {
    setError('');
    try {
      const res = await fetch(url, {
        method,
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': csrfToken() },
        body: JSON.stringify(body),
      });
      if (!res.ok) throw new Error(failure);
      await fetchUsers();
      return true;
    } catch (e) {
      setError(e.message);
      return false;
    }
  }

  async function createUser(e) {
    e.preventDefault();
    if (await send('/api/users', 'POST', form, 'Failed to create user')) {
      setShowForm(false);
      setForm({ email: '', role: 'TELLER' });
    }
  }

  const field = 'rounded-full border border-white/10 bg-neutral-900 px-4 py-2 text-sm';
  const primary = `${gradient} rounded-full px-5 py-2 text-sm font-medium text-white`;

  return (
    <Panel title="User management" action={
      <button className={primary} onClick={() => setShowForm(!showForm)}>
        {showForm ? 'Cancel' : 'Create employee'}
      </button>
    }>
      {error && <p className="mb-3 text-red-600">{error}</p>}

      {showForm && (
        <form onSubmit={createUser} className="mb-5 flex flex-wrap gap-3">
          <input className={field} type="email" placeholder="name@gmail.com" value={form.email}
          pattern="(?=[a-zA-Z0-9.]{6,30}@)[a-zA-Z0-9]+(\.[a-zA-Z0-9]+)*@gmail\.com"
          title="Enter a valid Gmail address"
          onChange={(e) => setForm({ ...form, email: e.target.value.trim() })} required />
          <select className={field} value={form.role}
            onChange={(e) => setForm({ ...form, role: e.target.value })}>
            <option value="TELLER">Teller</option>
            <option value="MANAGER">Manager</option>
          </select>
          <button className={primary}>Create</button>
        </form>
      )}

      {loading ? <p>Loading users...</p> : (
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead className="text-left text-neutral-400">
              <tr>{['Email', 'Role', 'Status', 'Actions'].map((h) => <th key={h} className="p-3">{h}</th>)}</tr>
            </thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.id} className="border-t border-neutral-100">
                  <td className="p-3 font-medium">{u.email}</td>
                  <td className="p-3">{u.role}</td>
                  <td className="p-3"><Badge status={u.enabled ? 'ACTIVE' : 'BLOCKED'} /></td>
                  <td className="flex gap-2 p-3">
                    {u.role !== 'ADMIN' && u.role !== 'CUSTOMER' && (
                      <select className={field} value={u.role}
                        onChange={(e) => send(`/api/users/${u.id}/role`, 'PUT',
                          { role: e.target.value }, 'Failed to update role')}>
                        <option value="TELLER">Teller</option>
                        <option value="MANAGER">Manager</option>
                      </select>
                    )}
                    <button className={field}
                      onClick={() => send(`/api/users/${u.id}/enabled`, 'PUT',
                        { enabled: !u.enabled }, 'Failed to update status')}>
                      {u.enabled ? 'Disable' : 'Enable'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </Panel>
  );
}