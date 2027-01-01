import { useEffect, useState } from 'react';
import apiRequest from './api.js';
//import Assistant from './Assistant.jsx';
import { Modal, gradient } from './ui.jsx';

const B_URL = '/api/beneficiaries';
const EMPTY = { accountId: '', name: '', accountNumber: '', ifsc: '', bankName: '', nickname: '' };
const FIELDS = [
  ['name', 'Beneficiary Name', true],
  ['accountNumber', 'Beneficiary Account Number', true],
  ['ifsc', 'IFSC', true],
  ['bankName', 'Bank Name'],
  ['nickname', 'Nickname'],
];
const field = 'w-full rounded-xl border border-white/10 bg-neutral-900 px-4 py-3 text-sm text-white outline-none focus:border-purple-500/50';
const secondary = 'rounded-xl border border-white/10 bg-white/5 px-5 py-2.5 text-sm text-white hover:bg-white/10';

function Fields({ values, onChange }) {
  return FIELDS.map(([key, label, required]) => (
    <label key={key} className="block text-sm text-neutral-400">
      {label}
      <input
        className={`${field} mt-1`}
        value={values[key] || ''}
        required={required}
        maxLength={key === 'ifsc' ? 11 : undefined}
        onChange={(e) => onChange({
          ...values,
          [key]: key === 'ifsc' ? e.target.value.toUpperCase() : e.target.value,
        })}
      />
    </label>
  ));
}

const toBody = (f) => JSON.stringify({ ...f, accountId: Number(f.accountId) });

const resultOf = (b) => (b.status === 'VERIFICATION_FAILED'
  ? { ok: false, text: `Verification failed: ${b.failureReason}` }
  : { ok: true, text: 'Checks passed (simulated penny drop). Enter the OTP sent to your email.' });

/** mode: 'form' = add form only, 'details' = list/actions only, 'full' = both */
export default function BeneficiaryPage({ me, mode = 'full' }) {
  const isManager = me.roles?.includes('ROLE_MANAGER');
  const isCustomer = me.roles?.includes('ROLE_CUSTOMER');
  const isStaff = isManager || me.roles?.includes('ROLE_TELLER') || me.roles?.includes('ROLE_ADMIN');
  const showForm = (mode === 'form') && isCustomer;
  const showDetails = mode === 'details' || mode === 'full';

  const [accounts, setAccounts] = useState([]);
  const [beneficiaries, setBeneficiaries] = useState([]);
  const [loading, setLoading] = useState(true);
  const [message, setMessage] = useState(null);
  const [busy, setBusy] = useState(false);
  const [form, setForm] = useState(EMPTY);
  const [editing, setEditing] = useState(null);
  const [adding, setAdding] = useState(false);
  const [otps, setOtps] = useState({});

  async function load() {
    const data = await apiRequest(isStaff ? B_URL : `${B_URL}/me`);
    setBeneficiaries(Array.isArray(data) ? data : []);
  }

  useEffect(() => {
    async function init() {
      try {
        if (isCustomer) {
          const data = await apiRequest('/api/accounts/me');
          setAccounts(Array.isArray(data) ? data : []);
        }
        if (showDetails) await load();
      } catch (e) {
        setMessage({ ok: false, text: e.message });
      } finally {
        setLoading(false);
      }
    }
    init();
  }, []);

  // runs an action, shows its message and reloads the list
  async function run(action) {
    setBusy(true);
    setMessage(null);
    try {
      setMessage(await action());
    } catch (e) {
      setMessage({ ok: false, text: e.message });
    }
    if (showDetails) {
      try {
        await load();
      } catch (e) {
        setMessage({ ok: false, text: e.message });
      }
    }
    setBusy(false);
  }

  function handleAdd(e) {
    e.preventDefault();
    run(async () => {
      const saved = await apiRequest(B_URL, { method: 'POST', body: toBody(form) });
      setForm(EMPTY);
      setAdding(false);
      return resultOf(saved);
    });
  }

  function handleUpdate(e) {
    e.preventDefault();
    const { id, ...values } = editing;
    run(async () => {
      const saved = await apiRequest(`${B_URL}/${id}`, { method: 'PUT', body: toBody(values) });
      setEditing(null);
      return resultOf(saved);
    });
  }

  function handleOtp(e, id) {
    e.preventDefault();
    run(async () => {
      await apiRequest(`${B_URL}/${id}/otp`, {
        method: 'POST',
        body: JSON.stringify({ otp: otps[id] }),
      });
      setOtps({ ...otps, [id]: '' });
      return { ok: true, text: 'OTP verified. The waiting period has started.' };
    });
  }

  const resend = (id) => run(async () => {
    await apiRequest(`${B_URL}/${id}/otp/resend`, { method: 'POST' });
    return { ok: true, text: 'A new OTP has been sent.' };
  });

  function remove(id) {
    if (!window.confirm('Delete this beneficiary?')) return;
    run(async () => {
      await apiRequest(`${B_URL}/${id}`, { method: 'DELETE' });
      return { ok: true, text: 'Beneficiary deleted.' };
    });
  }

  const approve = (id) => run(async () => {
    await apiRequest(`${B_URL}/${id}/approve`, { method: 'PUT' });
    return { ok: true, text: 'Beneficiary approved.' };
  });

  function reject(id) {
    const reason = window.prompt('Rejection reason (optional):');
    if (reason === null) return; // Cancel was clicked
    run(async () => {
      await apiRequest(`${B_URL}/${id}/reject`, {
        method: 'PUT',
        body: JSON.stringify({ rejectionReason: reason }),
      });
      return { ok: true, text: 'Beneficiary rejected.' };
    });
  }

  const startEdit = (b) => setEditing({
    id: b.id,
    accountId: b.accountId,
    name: b.name,
    accountNumber: b.beneficiaryAccountNumber,
    ifsc: b.ifsc || '',
    bankName: b.bankName || '',
    nickname: b.nickname || '',
  });

  if (loading) return <main><p>Loading...</p></main>;

  const notice = message && (
    <p style={{ color: message.ok ? 'green' : 'crimson' }}>{message.text}</p>
  );

  return (
    <main>
      {mode === 'full' && (
        <div className="mb-5 flex items-center justify-between">
          <h1>Beneficiaries</h1>
          {isCustomer && (
            <button type="button" onClick={() => setAdding(true)}
              className="rounded-xl border border-white/10 bg-white/5 px-5 py-3 text-sm hover:bg-purple-600/30 text-white inline-flex items-center gap-2">
              <span className="text-purple-400 font-bold">+</span> Add Beneficiaries
            </button>
          )}
        </div>
      )}
      {mode !== 'full' && <h1>Beneficiaries</h1>}
      {!editing && !adding && notice}
      
      {/* {isCustomer && (
        <Assistant
          onDone={() => {
            if (showDetails) {
              load().catch((e) => setMessage({ ok: false, text: e.message }));
            }
          }}
        />
      )} */}

      {showForm && (
        <section>
          {mode !== 'form' && <h2>Add Beneficiary</h2>}
          <form onSubmit={handleAdd} className="max-w-md space-y-4 text-left">
            <label className="block text-sm text-neutral-400">
              Your Account
              <select value={form.accountId} required className={`${field} mt-1`}
                onChange={(e) => setForm({ ...form, accountId: e.target.value })}>
                <option value="">Select account</option>
                {accounts.filter((a) => a.status === 'ACTIVE').map((a) => (
                  <option key={a.id} value={a.id}>{a.accountNumber}</option>
                ))}
              </select>
            </label>
            <Fields values={form} onChange={setForm} />
            <button disabled={busy} className={`${gradient} rounded-xl px-5 py-2.5 text-sm font-medium text-white disabled:opacity-50`}>
              {busy ? 'Please wait...' : 'Add Beneficiary'}
            </button>
          </form>
        </section>
      )}

      {showDetails && (
        <section>
          <h2>{isStaff ? 'All Beneficiaries' : 'My Beneficiaries'}</h2>
          {beneficiaries.length === 0 ? <p>No beneficiaries found.</p> : (
            <table style={{ width: '100%', textAlign: 'left' }}>
              <thead>
                <tr>
                  <th>Name</th><th>Account #</th><th>IFSC</th><th>Status</th>
                  <th>Waiting Period Ends</th><th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {beneficiaries.map((b) => {
                  const open = b.status === 'PENDING' || b.status === 'VERIFICATION_FAILED';
                  return (
                    <tr key={b.id}>
                      <td>{b.name}</td>
                      <td>{b.beneficiaryAccountNumber}</td>
                      <td>{b.ifsc || '-'}</td>
                      <td>
                        {b.status}
                        {b.failureReason && <div><small>{b.failureReason}</small></div>}
                      </td>
                      <td>{b.waitingPeriodEndsAt && b.status === 'VERIFIED'
                        ? new Date(b.waitingPeriodEndsAt).toLocaleString() : '-'}</td>
                      <td>
                        {isCustomer && b.status === 'PENDING' && b.ifsc && (
                          <form onSubmit={(e) => handleOtp(e, b.id)}>
                            <input value={otps[b.id] || ''} required placeholder="6-digit OTP"
                              inputMode="numeric" pattern="\d{6}" maxLength={6}
                              onChange={(e) => setOtps({ ...otps, [b.id]: e.target.value })} />
                            <button disabled={busy}>Verify</button>
                            <button type="button" disabled={busy} onClick={() => resend(b.id)}>Resend</button>
                          </form>
                        )}
                        {isCustomer && open && <button onClick={() => startEdit(b)}>Edit</button>}
                        {isCustomer && (open || b.status === 'VERIFIED') && (
                          <button disabled={busy} onClick={() => remove(b.id)}>Delete</button>
                        )}
                        {isManager && b.status === 'VERIFIED' && (
                          <>
                            <button disabled={busy} onClick={() => approve(b.id)}>Approve</button>
                            <button disabled={busy} onClick={() => reject(b.id)}>Reject</button>
                          </>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          )}
        </section>
      )}

      {adding && (
        <Modal title="Add Beneficiary" onClose={() => setAdding(false)}>
          <form onSubmit={handleAdd} className="space-y-4 text-left">
            {notice}
            <label className="block text-sm text-neutral-400">
              Your Account
              <select value={form.accountId} required className={`${field} mt-1`}
                onChange={(e) => setForm({ ...form, accountId: e.target.value })}>
                <option value="">Select account</option>
                {accounts.filter((a) => a.status === 'ACTIVE').map((a) => (
                  <option key={a.id} value={a.id}>{a.accountNumber}</option>
                ))}
              </select>
            </label>
            <Fields values={form} onChange={setForm} />
            <div className="flex flex-wrap gap-3 pt-2">
              <button type="submit" disabled={busy} className={`${gradient} rounded-xl px-5 py-2.5 text-sm font-medium text-white disabled:opacity-50`}>
                {busy ? 'Please wait...' : 'Add Beneficiary'}
              </button>
              <button type="button" className={secondary} onClick={() => setAdding(false)}>
                Cancel
              </button>
            </div>
          </form>
        </Modal>
      )}

      {editing && (
        <Modal title="Edit Beneficiary" onClose={() => setEditing(null)}>
          <form onSubmit={handleUpdate} className="space-y-4 text-left">
            {notice}
            <label className="block text-sm text-neutral-400">
              Your Account
              <select value={editing.accountId} required className={`${field} mt-1`}
                onChange={(e) => setEditing({ ...editing, accountId: e.target.value })}>
                <option value="">Select account</option>
                {accounts.filter((a) => a.status === 'ACTIVE').map((a) => (
                  <option key={a.id} value={a.id}>{a.accountNumber}</option>
                ))}
              </select>
            </label>
            <Fields values={editing} onChange={setEditing} />
            <div className="flex flex-wrap gap-3 pt-2">
              <button type="submit" disabled={busy} className={`${gradient} rounded-xl px-5 py-2.5 text-sm font-medium text-white disabled:opacity-50`}>
                {busy ? 'Saving...' : 'Save'}
              </button>
              <button type="button" className={secondary} onClick={() => setEditing(null)}>
                Cancel
              </button>
            </div>
          </form>
        </Modal>
      )}
    </main>
  );
}
