import { useEffect, useState } from 'react';
import apiRequest from './api.js';

const emptyForm = { fullName: '', phoneNumber: '', dateOfBirth: '', address: '' };

function toForm(profile) {
  return {
    fullName: profile.fullName ?? '',
    phoneNumber: profile.phoneNumber ?? '',
    dateOfBirth: profile.dateOfBirth ?? '',
    address: profile.address ?? '',
  };
}

function validate(form) {
  const errors = {};
  if (!form.fullName.trim()) errors.fullName = 'Full name is required';
  if (!form.phoneNumber.trim()) errors.phoneNumber = 'Phone number is required';
  if (!form.dateOfBirth) errors.dateOfBirth = 'Date of birth is required';
  else if (Number.isNaN(new Date(form.dateOfBirth).getTime())) errors.dateOfBirth = 'Enter a valid date';
  else if (new Date(form.dateOfBirth) > new Date()) errors.dateOfBirth = 'Date of birth cannot be in the future';
  if (!form.address.trim()) errors.address = 'Address is required';
  return errors;
}

function Field({ label, error, children }) {
  return (
    <label style={{ display: 'block', marginBottom: '0.75rem', textAlign: 'left' }}>
      {label}
      <div style={{ marginTop: '0.25rem' }}>{children}</div>
      {error && <span style={{ color: 'crimson', fontSize: '0.85em' }}>{error}</span>}
    </label>
  );
}

export default function CustomerProfilePage({ me, onLogout }) {
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(null);
  const [actionError, setActionError] = useState(null);
  const [success, setSuccess] = useState(null);
  const [form, setForm] = useState(emptyForm);
  const [fieldErrors, setFieldErrors] = useState({});
const [editing, setEditing] = useState(false);
const [saving, setSaving] = useState(false);
const [reloadKey, setReloadKey] = useState(0);

const [accounts, setAccounts] = useState([]);
const [accountsLoading, setAccountsLoading] = useState(false);
const [accountsError, setAccountsError] = useState(null);
const [applying, setApplying] = useState(false);
const [applyForm, setApplyForm] = useState({ accountType: 'SAVINGS', initialDeposit: '' });
const [applyError, setApplyError] = useState(null);
const [applySuccess, setApplySuccess] = useState(null);

  useEffect(() => {
    let cancelled = false;
    async function load() {
      setLoading(true);
      setLoadError(null);
      try {
        const data = await apiRequest('/api/customers/me');
        if (cancelled) return;
        setProfile(data);
        setForm(toForm(data));
        setEditing(false);
      } catch (e) {
        if (cancelled) return;
        if (e.status === 404) {
          setProfile(null);
          setForm(emptyForm);
        } else {
          setLoadError(e.message);
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    }
    load();
    return () => {
      cancelled = true;
    };
  }, [reloadKey]);

  useEffect(() => {
    let cancelled = false;
    async function loadAccounts() {
      if (!profile) return;
      setAccountsLoading(true);
      setAccountsError(null);
      try {
        const data = await apiRequest('/api/accounts/me');
        if (cancelled) return;
        setAccounts(Array.isArray(data) ? data : []);
      } catch (e) {
        if (cancelled) return;
        setAccountsError(e.message);
      } finally {
        if (!cancelled) setAccountsLoading(false);
      }
    }
    loadAccounts();
    return () => {
      cancelled = true;
    };
  }, [profile]);

  function handleChange(e) {
    const { name, value } = e.target;
    setForm((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: undefined }));
  }

  async function handleSubmit(e) {
    e.preventDefault();
    const validationErrors = validate(form);
    setFieldErrors(validationErrors);
    if (Object.keys(validationErrors).length > 0) return;

    setSaving(true);
    setActionError(null);
    setSuccess(null);
    try {
      const isCreate = profile === null;
      const saved = await apiRequest(isCreate ? '/api/customers/profile' : '/api/customers/me', {
        method: isCreate ? 'POST' : 'PUT',
        body: JSON.stringify(form),
      });
      setProfile(saved);
      setForm(toForm(saved));
      setEditing(false);
      setSuccess(isCreate ? 'Profile created successfully.' : 'Profile updated successfully.');
    } catch (e) {
      setActionError(e.message);
    } finally {
      setSaving(false);
    }
  }

  function validateApply(f) {
    const errors = {};
    if (!f.initialDeposit.trim()) errors.initialDeposit = 'Initial deposit is required';
    else if (isNaN(Number(f.initialDeposit)) || Number(f.initialDeposit) <= 0) errors.initialDeposit = 'Enter a valid positive amount';
    return errors;
  }

  async function handleApply(e) {
    e.preventDefault();
    const errors = validateApply(applyForm);
    setApplyError(errors.initialDeposit || null);
    if (errors.initialDeposit) return;
    setApplying(true);
    setApplyError(null);
    setApplySuccess(null);
    try {
      const saved = await apiRequest('/api/accounts/apply', {
        method: 'POST',
        body: JSON.stringify({ accountType: applyForm.accountType, initialDeposit: Number(applyForm.initialDeposit) }),
      });
      setAccounts((prev) => [saved, ...prev]);
      setApplyForm({ accountType: 'SAVINGS', initialDeposit: '' });
      setApplySuccess('Account application submitted successfully.');
    } catch (e) {
      setApplyError(e.message);
    } finally {
      setApplying(false);
    }
  }

  function startEdit() {
    setForm(toForm(profile));
    setFieldErrors({});
    setActionError(null);
    setSuccess(null);
    setEditing(true);
  }

  function cancelEdit() {
    setEditing(false);
    setForm(profile ? toForm(profile) : emptyForm);
    setFieldErrors({});
    setActionError(null);
  }

  if (loading) {
    return (
      <main>
        <h1>Customer Profile</h1>
        <p>Loading...</p>
        <button onClick={onLogout}>Logout</button>
      </main>
    );
  }

  if (loadError) {
    return (
      <main>
        <h1>Customer Profile</h1>
        <p style={{ color: 'crimson' }}>{loadError}</p>
        <button
          onClick={() => {
            setLoadError(null);
            setReloadKey((k) => k + 1);
          }}
        >
          Retry
        </button>
        <button onClick={onLogout}>Logout</button>
      </main>
    );
  }

  const showForm = profile === null || editing;

  return (
    <main>
      <h1>Customer Profile</h1>
      <p>Logged in as {me.email}</p>
      <button onClick={onLogout}>Logout</button>

      {success && <p style={{ color: 'green' }}>{success}</p>}

      {showForm ? (
        <form onSubmit={handleSubmit} noValidate style={{ maxWidth: '28rem', textAlign: 'left', margin: '1rem auto' }}>
          <Field label="Full name" error={fieldErrors.fullName}>
            <input name="fullName" value={form.fullName} onChange={handleChange} style={{ width: '100%', padding: '0.4rem' }} />
          </Field>
          <Field label="Phone number" error={fieldErrors.phoneNumber}>
            <input name="phoneNumber" value={form.phoneNumber} onChange={handleChange} style={{ width: '100%', padding: '0.4rem' }} />
          </Field>
          <Field label="Date of birth" error={fieldErrors.dateOfBirth}>
            <input type="date" name="dateOfBirth" value={form.dateOfBirth} onChange={handleChange} style={{ padding: '0.4rem' }} />
          </Field>
          <Field label="Address" error={fieldErrors.address}>
            <textarea name="address" value={form.address} onChange={handleChange} rows={3} style={{ width: '100%', padding: '0.4rem' }} />
          </Field>

          {actionError && <p style={{ color: 'crimson' }}>{actionError}</p>}

          <button type="submit" disabled={saving}>
            {saving ? 'Saving...' : profile === null ? 'Create Profile' : 'Save Changes'}
          </button>
          {profile !== null && editing && (
            <button type="button" onClick={cancelEdit} style={{ marginLeft: '0.5rem' }}>
              Cancel
            </button>
          )}
        </form>
      ) : (
        <div style={{ maxWidth: '28rem', textAlign: 'left', margin: '1rem auto' }}>
          <h2>Profile Details</h2>
          <p><strong>Full name:</strong> {profile.fullName}</p>
          <p><strong>Phone number:</strong> {profile.phoneNumber}</p>
          <p><strong>Date of birth:</strong> {profile.dateOfBirth}</p>
          <p><strong>Address:</strong> {profile.address}</p>
          <button onClick={startEdit}>Edit</button>
        </div>
      )}

      {profile && (
        <section style={{ maxWidth: '28rem', textAlign: 'left', margin: '1rem auto' }}>
          <h2>My Accounts</h2>
          {accountsLoading && <p>Loading accounts...</p>}
          {accountsError && <p style={{ color: 'crimson' }}>{accountsError}</p>}
          {!accountsLoading && accounts.length === 0 && <p>No accounts yet. Apply for one below.</p>}
          {!accountsLoading && accounts.length > 0 && (
            <table style={{ width: '100%', borderCollapse: 'collapse', marginBottom: '1rem' }}>
              <thead>
                <tr>
                  <th style={{ textAlign: 'left' }}>Account Number</th>
                  <th style={{ textAlign: 'left' }}>Type</th>
                  <th style={{ textAlign: 'left' }}>Balance</th>
                  <th style={{ textAlign: 'left' }}>Status</th>
                </tr>
              </thead>
              <tbody>
                {accounts.map((a) => (
                  <tr key={a.id} style={{ borderBottom: '1px solid #eee' }}>
                    <td style={{ padding: '0.5rem 0' }}>{a.accountNumber}</td>
                    <td style={{ padding: '0.5rem 0' }}>{a.accountType}</td>
                    <td style={{ padding: '0.5rem 0' }}>{a.balance}</td>
                    <td style={{ padding: '0.5rem 0' }}>{a.status}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          <h3 style={{ marginTop: '1.5rem' }}>Apply for a New Account</h3>
          <form onSubmit={handleApply} noValidate style={{ marginBottom: '1rem' }}>
            <label style={{ display: 'block', marginBottom: '0.25rem' }}>Account type</label>
            <select
              name="accountType"
              value={applyForm.accountType}
              onChange={(e) => setApplyForm({ ...applyForm, accountType: e.target.value })}
              style={{ padding: '0.4rem', marginRight: '0.5rem' }}
            >
              <option value="SAVINGS">Savings</option>
              <option value="CURRENT">Current</option>
            </select>
            <label style={{ display: 'block', marginTop: '0.5rem', marginBottom: '0.25rem' }}>Initial deposit</label>
            <input
              name="initialDeposit"
              type="number"
              step="0.01"
              min="0"
              value={applyForm.initialDeposit}
              onChange={(e) => setApplyForm({ ...applyForm, initialDeposit: e.target.value })}
              style={{ padding: '0.4rem', marginRight: '0.5rem' }}
            />
            {applyError && <span style={{ color: 'crimson', marginLeft: '0.5rem' }}>{applyError}</span>}
            <button type="submit" disabled={applying} style={{ marginTop: '0.5rem', padding: '0.4rem 0.8rem' }}>
              {applying ? 'Applying...' : 'Apply'}
            </button>
            {applySuccess && <p style={{ color: 'green', marginTop: '0.5rem' }}>{applySuccess}</p>}
          </form>
        </section>
      )}
    </main>
  );
}
