import { useEffect, useState } from 'react';
import apiRequest from './api.js';

const B_URL = '/api/beneficiaries';

export default function BeneficiaryPage({ me, onLogout }) {
  const isStaff = me.roles?.includes('ROLE_MANAGER') || me.roles?.includes('ROLE_TELLER') || me.roles?.includes('ROLE_ADMIN');
  const isManager = me.roles?.includes('ROLE_MANAGER');
  const isCustomer = me.roles?.includes('ROLE_CUSTOMER');

  const [accounts, setAccounts] = useState([]);
  const [beneficiaries, setBeneficiaries] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [actionError, setActionError] = useState(null);
  const [success, setSuccess] = useState(null);

  const [form, setForm] = useState({ accountId: '', name: '', accountNumber: '', bankName: '', nickname: '' });
  const [submitting, setSubmitting] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [editForm, setEditForm] = useState({});

  async function loadAccounts() {
    if (!isCustomer) return;
    try {
      const data = await apiRequest('/api/accounts/me');
      setAccounts(Array.isArray(data) ? data : []);
    } catch (e) {
      setError(e.message);
    }
  }

  async function loadBeneficiaries() {
    setLoading(true);
    setError(null);
    try {
      const url = isStaff ? B_URL : `${B_URL}/me`;
      const data = await apiRequest(url);
      setBeneficiaries(Array.isArray(data) ? data : []);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadAccounts();
    loadBeneficiaries();
  }, []);

  async function handleAdd(e) {
    e.preventDefault();
    setSubmitting(true);
    setActionError(null);
    setSuccess(null);
    try {
      await apiRequest(B_URL, {
        method: 'POST',
        body: JSON.stringify({
          accountId: Number(form.accountId),
          name: form.name,
          accountNumber: form.accountNumber,
          bankName: form.bankName,
          nickname: form.nickname,
        }),
      });
      setSuccess('Beneficiary added. Pending approval or waiting period.');
      setForm({ accountId: '', name: '', accountNumber: '', bankName: '', nickname: '' });
      loadBeneficiaries();
    } catch (e) {
      setActionError(e.message);
    } finally {
      setSubmitting(false);
    }
  }

  async function handleUpdate(id) {
    setActionError(null);
    setSuccess(null);
    try {
      await apiRequest(`${B_URL}/${id}`, {
        method: 'PUT',
        body: JSON.stringify({
          accountId: Number(editForm.accountId),
          name: editForm.name,
          accountNumber: editForm.accountNumber,
          bankName: editForm.bankName,
          nickname: editForm.nickname,
        }),
      });
      setSuccess('Beneficiary updated.');
      setEditingId(null);
      loadBeneficiaries();
    } catch (e) {
      setActionError(e.message);
    }
  }

  async function handleDelete(id) {
    if (!window.confirm('Delete this beneficiary?')) return;
    setActionError(null);
    setSuccess(null);
    try {
      await apiRequest(`${B_URL}/${id}`, { method: 'DELETE' });
      setSuccess('Beneficiary deleted.');
      loadBeneficiaries();
    } catch (e) {
      setActionError(e.message);
    }
  }

  async function handleApprove(id) {
    setActionError(null);
    setSuccess(null);
    try {
      await apiRequest(`${B_URL}/${id}/approve`, { method: 'PUT' });
      setSuccess('Beneficiary approved.');
      loadBeneficiaries();
    } catch (e) {
      setActionError(e.message);
    }
  }

  async function handleReject(id) {
    const reason = window.prompt('Rejection reason (optional):') || '';
    setActionError(null);
    setSuccess(null);
    try {
      await apiRequest(`${B_URL}/${id}/reject`, { method: 'PUT', body: JSON.stringify({ rejectionReason: reason }) });
      setSuccess('Beneficiary rejected.');
      loadBeneficiaries();
    } catch (e) {
      setActionError(e.message);
    }
  }

  if (loading) {
    return (
      <main>
        <h1>Beneficiaries</h1>
        <p>Loading...</p>
        <button onClick={onLogout}>Logout</button>
      </main>
    );
  }

  return (
    <main>
      <h1>Beneficiaries</h1>
      <p>Logged in as {me.email}</p>
      <button onClick={onLogout}>Logout</button>

      {success && <p style={{ color: 'green' }}>{success}</p>}
      {actionError && <p style={{ color: 'crimson' }}>{actionError}</p>}
      {error && <p style={{ color: 'crimson' }}>{error}</p>}

      {isCustomer && (
        <section style={{ marginTop: '1.5rem' }}>
          <h2>Add Beneficiary</h2>
          <form onSubmit={handleAdd} noValidate style={{ maxWidth: '28rem', textAlign: 'left', margin: '1rem auto' }}>
            <label style={{ display: 'block', marginBottom: '0.25rem' }}>Your Account</label>
            <select value={form.accountId} onChange={(e) => setForm({ ...form, accountId: e.target.value })} required style={{ padding: '0.4rem', marginBottom: '0.5rem', width: '100%' }}>
              <option value="">Select account</option>
              {accounts.map((a) => <option key={a.id} value={a.id}>{a.accountNumber}</option>)}
            </select>
            <label style={{ display: 'block', marginBottom: '0.25rem' }}>Beneficiary Name</label>
            <input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required style={{ padding: '0.4rem', marginBottom: '0.5rem', width: '100%' }} />
            <label style={{ display: 'block', marginBottom: '0.25rem' }}>Beneficiary Account Number</label>
            <input value={form.accountNumber} onChange={(e) => setForm({ ...form, accountNumber: e.target.value })} required style={{ padding: '0.4rem', marginBottom: '0.5rem', width: '100%' }} />
            <label style={{ display: 'block', marginBottom: '0.25rem' }}>Bank Name</label>
            <input value={form.bankName} onChange={(e) => setForm({ ...form, bankName: e.target.value })} style={{ padding: '0.4rem', marginBottom: '0.5rem', width: '100%' }} />
            <label style={{ display: 'block', marginBottom: '0.25rem' }}>Nickname</label>
            <input value={form.nickname} onChange={(e) => setForm({ ...form, nickname: e.target.value })} style={{ padding: '0.4rem', marginBottom: '0.5rem', width: '100%' }} />
            <button type="submit" disabled={submitting} style={{ padding: '0.4rem 0.8rem' }}>
              {submitting ? 'Adding...' : 'Add Beneficiary'}
            </button>
          </form>
        </section>
      )}

      <section style={{ marginTop: '1.5rem' }}>
        <h2>{isStaff ? 'All Beneficiaries' : 'My Beneficiaries'}</h2>
        {beneficiaries.length === 0 ? (
          <p>No beneficiaries found.</p>
        ) : (
          <table style={{ width: '100%', borderCollapse: 'collapse' }}>
            <thead>
              <tr>
                <th style={{ textAlign: 'left' }}>Name</th>
                <th style={{ textAlign: 'left' }}>Account #</th>
                <th style={{ textAlign: 'left' }}>Bank</th>
                <th style={{ textAlign: 'left' }}>Status</th>
                <th style={{ textAlign: 'left' }}>Waiting Period Ends</th>
                <th style={{ textAlign: 'left' }}>Actions</th>
              </tr>
            </thead>
            <tbody>
              {beneficiaries.map((b) => (
                <tr key={b.id} style={{ borderBottom: '1px solid #eee' }}>
                  <td style={{ padding: '0.5rem 0' }}>{b.name}</td>
                  <td style={{ padding: '0.5rem 0' }}>{b.beneficiaryAccountNumber}</td>
                  <td style={{ padding: '0.5rem 0' }}>{b.bankName || '-'}</td>
                  <td style={{ padding: '0.5rem 0' }}>{b.status} {b.active ? '(Active)' : ''}</td>
                  <td style={{ padding: '0.5rem 0' }}>{b.waitingPeriodEndsAt || '-'}</td>
                  <td style={{ padding: '0.5rem 0' }}>
                    {isCustomer && b.status === 'PENDING' && (
                      <>
                        {editingId === b.id ? (
                          <>
                            <button onClick={() => handleUpdate(b.id)} style={{ marginRight: '0.3rem' }}>Save</button>
                            <button onClick={() => setEditingId(null)}>Cancel</button>
                          </>
                        ) : (
                          <>
                            <button onClick={() => { setEditingId(b.id); setEditForm({ accountId: b.accountId, name: b.name, accountNumber: b.beneficiaryAccountNumber, bankName: b.bankName, nickname: b.nickname }); }} style={{ marginRight: '0.3rem' }}>Edit</button>
                            <button onClick={() => handleDelete(b.id)} style={{ marginRight: '0.3rem' }}>Delete</button>
                          </>
                        )}
                      </>
                    )}
                    {isManager && b.status === 'PENDING' && (
                      <>
                        <button onClick={() => handleApprove(b.id)} style={{ marginRight: '0.3rem' }}>Approve</button>
                        <button onClick={() => handleReject(b.id)}>Reject</button>
                      </>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      {editingId && (
        <div style={{ position: 'fixed', top: 0, left: 0, right: 0, bottom: 0, background: 'rgba(0,0,0,0.5)', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
          <div style={{ background: 'white', padding: '1.5rem', borderRadius: '8px', maxWidth: '28rem', width: '90%' }}>
            <h2>Edit Beneficiary</h2>
            <label style={{ display: 'block', marginBottom: '0.25rem' }}>Name</label>
            <input value={editForm.name || ''} onChange={(e) => setEditForm({ ...editForm, name: e.target.value })} style={{ padding: '0.4rem', marginBottom: '0.5rem', width: '100%' }} />
            <label style={{ display: 'block', marginBottom: '0.25rem' }}>Account Number</label>
            <input value={editForm.accountNumber || ''} onChange={(e) => setEditForm({ ...editForm, accountNumber: e.target.value })} style={{ padding: '0.4rem', marginBottom: '0.5rem', width: '100%' }} />
            <label style={{ display: 'block', marginBottom: '0.25rem' }}>Bank Name</label>
            <input value={editForm.bankName || ''} onChange={(e) => setEditForm({ ...editForm, bankName: e.target.value })} style={{ padding: '0.4rem', marginBottom: '0.5rem', width: '100%' }} />
            <label style={{ display: 'block', marginBottom: '0.25rem' }}>Nickname</label>
            <input value={editForm.nickname || ''} onChange={(e) => setEditForm({ ...editForm, nickname: e.target.value })} style={{ padding: '0.4rem', marginBottom: '0.5rem', width: '100%' }} />
            <div style={{ marginTop: '1rem' }}>
              <button onClick={() => handleUpdate(editingId)} style={{ marginRight: '0.5rem' }}>Save</button>
              <button onClick={() => setEditingId(null)}>Cancel</button>
            </div>
          </div>
        </div>
      )}
    </main>
  );
}
