import { useEffect, useState } from 'react';
import apiRequest from './api.js';

const ACCOUNTS_URL = '/api/accounts';
const TX_URL = '/api/transactions';

const formatDateTime = (value) => {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  return date.toLocaleString('en-IN', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    hour12: true,
  });
};

/** mode: 'form' = deposit/withdraw only, 'details' = history only, 'full' = both */
export default function TransactionsPage({ me, mode = 'full' }) {
  const isStaff = me.roles?.includes('ROLE_MANAGER') || me.roles?.includes('ROLE_TELLER') || me.roles?.includes('ROLE_ADMIN');
  const showForm = mode === 'form' || mode === 'full';
  const showDetails = mode === 'details' || mode === 'full';

  const [accounts, setAccounts] = useState([]);
  const [transactions, setTransactions] = useState([]);
  const [loading, setLoading] = useState(showDetails);
  const [error, setError] = useState(null);
  const [actionError, setActionError] = useState(null);
  const [success, setSuccess] = useState(null);

  // filters
  const [filterAccount, setFilterAccount] = useState('');
  const [filterType, setFilterType] = useState('');
  const [filterStart, setFilterStart] = useState('');
  const [filterEnd, setFilterEnd] = useState('');
  const [filterSearch, setFilterSearch] = useState('');

  // deposit/withdraw form
  const [formType, setFormType] = useState('DEPOSIT');
  const [formAccount, setFormAccount] = useState('');
  const [formAmount, setFormAmount] = useState('');
  const [formDesc, setFormDesc] = useState('');
  const [submitting, setSubmitting] = useState(false);

  // detail view
  const [detail, setDetail] = useState(null);

  async function loadAccounts() {
    try {
      const data = await apiRequest(isStaff ? ACCOUNTS_URL : `${ACCOUNTS_URL}/me`);
      setAccounts(Array.isArray(data) ? data : []);
    } catch (e) {
      setError(e.message);
    }
  }

  async function loadTransactions() {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams();
      if (filterAccount) params.set('accountId', filterAccount);
      if (filterType) params.set('type', filterType);
      if (filterStart) params.set('startDate', filterStart);
      if (filterEnd) params.set('endDate', filterEnd);
      if (filterSearch) params.set('search', filterSearch);
      params.set('size', '100');
      const data = await apiRequest(`${TX_URL}?${params.toString()}`);
      setTransactions(Array.isArray(data?.content) ? data.content : (Array.isArray(data) ? data : []));
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadAccounts();
  }, []);

  useEffect(() => {
    if (showDetails) loadTransactions();
  }, [filterAccount, filterType, filterStart, filterEnd, showDetails]);

  async function handleSubmit(e) {
    e.preventDefault();
    setSubmitting(true);
    setActionError(null);
    setSuccess(null);
    try {
      const url = formType === 'DEPOSIT' ? `${TX_URL}/deposit` : `${TX_URL}/withdraw`;
      const saved = await apiRequest(url, {
        method: 'POST',
        body: JSON.stringify({ accountId: Number(formAccount), amount: Number(formAmount), description: formDesc }),
      });
      setSuccess(`${formType === 'DEPOSIT' ? 'Deposit' : 'Withdrawal'} of ${formAmount} completed. New balance: ${saved.balanceAfter}`);
      setFormAmount('');
      setFormDesc('');
      loadAccounts();
      if (showDetails) loadTransactions();
    } catch (e) {
      setActionError(e.message);
    } finally {
      setSubmitting(false);
    }
  }

  async function openDetail(id) {
    setActionError(null);
    try {
      const data = await apiRequest(`${TX_URL}/${id}`);
      setDetail(data);
    } catch (e) {
      setActionError(e.message);
    }
  }

  function downloadReceipt(id) {
    window.open(`${TX_URL}/${id}/receipt`, '_blank');
  }

  function downloadExport(format) {
    const params = new URLSearchParams();
    if (filterAccount) params.set('accountId', filterAccount);
    if (filterType) params.set('type', filterType);
    if (filterStart) params.set('startDate', filterStart);
    if (filterEnd) params.set('endDate', filterEnd);
    if (filterSearch) params.set('search', filterSearch);
    window.open(`${TX_URL}/export/${format}?${params.toString()}`, '_blank');
  }

  if (showDetails && loading && transactions.length === 0) {
    return (
      <main>
        {mode === 'full' && <h1>Transactions</h1>}
        <p>Loading...</p>
      </main>
    );
  }

  return (
    <main>
      {mode === 'full' && <h1>Transactions</h1>}

      {success && <p style={{ color: 'green' }}>{success}</p>}
      {actionError && <p style={{ color: 'crimson' }}>{actionError}</p>}
      {error && <p style={{ color: 'crimson' }}>{error}</p>}

      {showForm && (
        <section style={{ marginTop: mode === 'form' ? 0 : '1.5rem' }}>
          {mode !== 'form' && <h2>Deposit / Withdraw</h2>}
          <form onSubmit={handleSubmit} noValidate style={{ maxWidth: '28rem', textAlign: 'left', margin: '1rem auto' }}>
            <label style={{ display: 'block', marginBottom: '0.25rem' }}>Type</label>
            <select value={formType} onChange={(e) => setFormType(e.target.value)} style={{ padding: '0.4rem', marginBottom: '0.5rem' }}>
              <option value="DEPOSIT">Deposit</option>
              <option value="WITHDRAWAL">Withdrawal</option>
            </select>
            <label style={{ display: 'block', marginBottom: '0.25rem' }}>Account</label>
            <select value={formAccount} onChange={(e) => setFormAccount(e.target.value)} required style={{ padding: '0.4rem', marginBottom: '0.5rem', width: '100%' }}>
              <option value="">Select account</option>
              {accounts.map((a) => (
                <option key={a.id} value={a.id}>{a.accountNumber} ({a.status}) - {a.balance}</option>
              ))}
            </select>
            <label style={{ display: 'block', marginBottom: '0.25rem' }}>Amount</label>
            <input type="number" step="0.01" min="0" value={formAmount} onChange={(e) => setFormAmount(e.target.value)} required style={{ padding: '0.4rem', marginBottom: '0.5rem', width: '100%' }} />
            <label style={{ display: 'block', marginBottom: '0.25rem' }}>Description</label>
            <input value={formDesc} onChange={(e) => setFormDesc(e.target.value)} style={{ padding: '0.4rem', marginBottom: '0.5rem', width: '100%' }} />
            <button type="submit" disabled={submitting} style={{ padding: '0.4rem 0.8rem' }}>
              {submitting ? 'Processing...' : (formType === 'DEPOSIT' ? 'Deposit' : 'Withdraw')}
            </button>
          </form>
        </section>
      )}

      {showDetails && (
        <section style={{ marginTop: showForm ? '1.5rem' : 0 }}>
          <div style={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between', gap: '0.75rem', marginBottom: '0.75rem' }}>
            <h2 style={{ margin: 0 }}>Transaction History</h2>
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.5rem', alignItems: 'center' }}>
              <input
                placeholder="Search"
                value={filterSearch}
                onChange={(e) => setFilterSearch(e.target.value)}
                onKeyDown={(e) => e.key === 'Enter' && loadTransactions()}
                style={{ padding: '0.4rem' }}
              />
              <button onClick={loadTransactions} style={{ padding: '0.4rem 0.8rem' }}>Search</button>
            </div>
          </div>
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.5rem', marginBottom: '1rem', alignItems: 'center' }}>
            <select value={filterAccount} onChange={(e) => setFilterAccount(e.target.value)} style={{ padding: '0.4rem' }}>
              <option value="">All accounts</option>
              {accounts.map((a) => <option key={a.id} value={a.id}>{a.accountNumber}</option>)}
            </select>
            <select value={filterType} onChange={(e) => setFilterType(e.target.value)} style={{ padding: '0.4rem' }}>
              <option value="">All types</option>
              <option value="DEPOSIT">Deposit (Credit)</option>
              <option value="WITHDRAWAL">Withdrawal (Debit)</option>
            </select>
            <input type="date" value={filterStart} onChange={(e) => setFilterStart(e.target.value)} style={{ padding: '0.4rem' }} />
            <input type="date" value={filterEnd} onChange={(e) => setFilterEnd(e.target.value)} style={{ padding: '0.4rem' }} />
            <button onClick={() => downloadExport('pdf')} style={{ padding: '0.4rem 0.8rem' }}>Export PDF</button>
            <button onClick={() => downloadExport('excel')} style={{ padding: '0.4rem 0.8rem' }}>Export Excel</button>
          </div>

          {transactions.length === 0 ? (
            <p>No transactions found.</p>
          ) : (
            <table style={{ width: '100%', borderCollapse: 'collapse' }}>
              <thead>
                <tr>
                  <th style={{ textAlign: 'left' }}>Txn #</th>
                  <th style={{ textAlign: 'left' }}>Type</th>
                  <th style={{ textAlign: 'left' }}>Account</th>
                  <th style={{ textAlign: 'left' }}>Amount</th>
                  <th style={{ textAlign: 'left' }}>Balance After</th>
                  <th style={{ textAlign: 'left' }}>Date</th>
                  <th style={{ textAlign: 'left' }}>Actions</th>
                </tr>
              </thead>
              <tbody>
                {transactions.map((t) => (
                  <tr key={t.id} style={{ borderBottom: '1px solid #eee' }}>
                    <td style={{ padding: '0.5rem 0' }}>{t.transactionNumber}</td>
                    <td style={{ padding: '0.5rem 0' }}>{t.type}</td>
                    <td style={{ padding: '0.5rem 0' }}>{t.accountNumber}</td>
                    <td style={{ padding: '0.5rem 0' }}>{t.amount}</td>
                    <td style={{ padding: '0.5rem 0' }}>{t.balanceAfter}</td>
                    <td style={{ padding: '0.5rem 0' }}>{formatDateTime(t.createdAt)}</td>
                    <td style={{ padding: '0.5rem 0' }}>
                      <button onClick={() => openDetail(t.id)} style={{ marginRight: '0.3rem' }}>Detail</button>
                      <button onClick={() => downloadReceipt(t.id)}>Receipt</button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </section>
      )}

      {detail && (
        <div style={{ position: 'fixed', top: 0, left: 0, right: 0, bottom: 0, background: 'rgba(0,0,0,0.5)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 60 }}>
          <div style={{ background: 'white', color: 'black', padding: '1.5rem', borderRadius: '8px', maxWidth: '28rem', width: '90%' }}>
            <h2>Transaction Detail</h2>
            <p><strong>Txn #:</strong> {detail.transactionNumber}</p>
            <p><strong>Type:</strong> {detail.type}</p>
            <p><strong>Account:</strong> {detail.accountNumber}</p>
            <p><strong>Amount:</strong> {detail.amount}</p>
            <p><strong>Balance After:</strong> {detail.balanceAfter}</p>
            <p><strong>Description:</strong> {detail.description || '-'}</p>
            <p><strong>Date:</strong> {formatDateTime(detail.createdAt)}</p>
            <p><strong>Created By:</strong> {detail.createdBy || '-'}</p>
            <div style={{ marginTop: '1rem' }}>
              <button onClick={() => downloadReceipt(detail.id)} style={{ marginRight: '0.5rem' }}>Download Receipt</button>
              <button onClick={() => setDetail(null)}>Close</button>
            </div>
          </div>
        </div>
      )}
    </main>
  );
}
