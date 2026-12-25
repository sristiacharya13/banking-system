import { useEffect, useState } from 'react';
import apiRequest from './api.js';

export default function AccountManagementPage({ me, onLogout }) {
  const [pending, setPending] = useState([]);
  const [accounts, setAccounts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [actionError, setActionError] = useState(null);
  const [success, setSuccess] = useState(null);
  const [saving, setSaving] = useState({});

  const isManager = me.roles?.includes('ROLE_MANAGER');

  async function load() {
    setLoading(true);
    setError(null);
    try {
      const [pendingData, accountsData] = await Promise.all([
        isManager ? apiRequest('/api/accounts/pending') : null,
        apiRequest('/api/accounts'),
      ]);
      setPending(Array.isArray(pendingData) ? pendingData : []);
      setAccounts(Array.isArray(accountsData) ? accountsData : []);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
  }, []);

  const btnDisabled = (id) => !!saving[id];

  async function action(id, method, path, body) {
    setActionError(null);
    setSuccess(null);
    setSaving((prev) => ({ ...prev, [id]: true }));
    try {
      await apiRequest(path, { method, body: body ? JSON.stringify(body) : undefined });
      setSuccess(`Action completed on account ${id}.`);
      load();
    } catch (e) {
      setActionError(e.message);
    } finally {
      setSaving((prev) => ({ ...prev, [id]: false }));
    }
  }

  if (loading) {
    return (
      <main>
        <h1>Account Management</h1>
        <p>Loading...</p>
        <button onClick={onLogout}>Logout</button>
      </main>
    );
  }

  if (error) {
    return (
      <main>
        <h1>Account Management</h1>
        <p style={{ color: 'crimson' }}>{error}</p>
        <button onClick={load}>Retry</button>
        <button onClick={onLogout}>Logout</button>
      </main>
    );
  }

  return (
    <main>
      <h1>Account Management</h1>
      <p>Logged in as {me.email} ({me.roles.join(', ')})</p>
      <button onClick={onLogout}>Logout</button>

      {success && <p style={{ color: 'green' }}>{success}</p>}
      {actionError && <p style={{ color: 'crimson' }}>{actionError}</p>}

      <section style={{ marginTop: '1.5rem' }}>
        <h2>Pending Account Applications</h2>
        {pending.length === 0 ? (
          <p>No pending applications.</p>
        ) : (
          <table style={{ width: '100%', borderCollapse: 'collapse', marginBottom: '1rem' }}>
            <thead>
              <tr>
                <th style={{ textAlign: 'left' }}>Account Number</th>
                <th style={{ textAlign: 'left' }}>Type</th>
                <th style={{ textAlign: 'left' }}>Customer</th>
                <th style={{ textAlign: 'left' }}>Deposit</th>
                <th style={{ textAlign: 'left' }}>Applied</th>
                <th style={{ textAlign: 'left' }}>Actions</th>
              </tr>
            </thead>
            <tbody>
              {pending.map((a) => (
                <tr key={a.id} style={{ borderBottom: '1px solid #eee' }}>
                  <td style={{ padding: '0.5rem 0' }}>{a.accountNumber}</td>
                  <td style={{ padding: '0.5rem 0' }}>{a.accountType}</td>
                  <td style={{ padding: '0.5rem 0' }}>{a.customerName || a.customerEmail}</td>
                  <td style={{ padding: '0.5rem 0' }}>{a.balance}</td>
                  <td style={{ padding: '0.5rem 0' }}>{a.createdAt}</td>
                  <td style={{ padding: '0.5rem 0' }}>
                    {isManager && (
                      <>
                        <button
                          onClick={() => action(a.id, 'PUT', `/api/accounts/${a.id}/approve`)}
                          disabled={btnDisabled(a.id)}
                          style={{ marginRight: '0.3rem' }}
                        >
                          Approve
                        </button>
                        <input
                          id={`reject-reason-${a.id}`}
                          type="text"
                          placeholder="Reason"
                          style={{ padding: '0.25rem', marginRight: '0.3rem' }}
                        />
                        <button
                          onClick={() => {
                            const reason = document.getElementById(`reject-reason-${a.id}`).value;
                            action(a.id, 'PUT', `/api/accounts/${a.id}/reject`, { rejectionReason: reason });
                          }}
                          disabled={btnDisabled(a.id)}
                          style={{ marginRight: '0.3rem' }}
                        >
                          Reject
                        </button>
                      </>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      <section style={{ marginTop: '1.5rem' }}>
        <h2>All Accounts</h2>
        {accounts.length === 0 ? (
          <p>No accounts.</p>
        ) : (
          <table style={{ width: '100%', borderCollapse: 'collapse' }}>
            <thead>
              <tr>
                <th style={{ textAlign: 'left' }}>Account Number</th>
                <th style={{ textAlign: 'left' }}>Type</th>
                <th style={{ textAlign: 'left' }}>Customer</th>
                <th style={{ textAlign: 'left' }}>Balance</th>
                <th style={{ textAlign: 'left' }}>Status</th>
                <th style={{ textAlign: 'left' }}>Actions</th>
              </tr>
            </thead>
            <tbody>
              {accounts.map((a) => (
                <tr key={a.id} style={{ borderBottom: '1px solid #eee' }}>
                  <td style={{ padding: '0.5rem 0' }}>{a.accountNumber}</td>
                  <td style={{ padding: '0.5rem 0' }}>{a.accountType}</td>
                  <td style={{ padding: '0.5rem 0' }}>{a.customerName || a.customerEmail}</td>
                  <td style={{ padding: '0.5rem 0' }}>{a.balance}</td>
                  <td style={{ padding: '0.5rem 0' }}>{a.status}</td>
                  <td style={{ padding: '0.5rem 0' }}>
                    {a.status === 'APPROVED' && isManager && (
                      <button
                        onClick={() => action(a.id, 'PUT', `/api/accounts/${a.id}/activate`)}
                        disabled={btnDisabled(a.id)}
                      >
                        Activate
                      </button>
                    )}
                    {a.status === 'ACTIVE' && (
                      <button
                        onClick={() => action(a.id, 'PUT', `/api/accounts/${a.id}/freeze`)}
                        disabled={btnDisabled(a.id)}
                        style={{ marginLeft: '0.3rem' }}
                      >
                        Freeze
                      </button>
                    )}
                    {a.status === 'FROZEN' && (
                      <button
                        onClick={() => action(a.id, 'PUT', `/api/accounts/${a.id}/unfreeze`)}
                        disabled={btnDisabled(a.id)}
                        style={{ marginLeft: '0.3rem' }}
                      >
                        Unfreeze
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
    </main>
  );
}
