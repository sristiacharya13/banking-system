export const gradient = 'bg-gradient-to-br from-[#a855f7] to-[#6d28d9]';

export function Panel({ title, action, children, className = '' }) {
  return (
    <section className={`rounded-2xl border border-white/10 bg-[#0e0e12] p-5 ${className}`}>
      {title && (
        <div className="mb-4 flex items-center justify-between">
          <h2 className="font-semibold">{title}</h2>
          {action}
        </div>
      )}
      {children}
    </section>
  );
}

export function Modal({ title, onClose, children }) {
  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4"
      onClick={onClose}
      role="presentation"
    >
      <div
        className="relative flex max-h-[90vh] w-full max-w-4xl flex-col overflow-hidden rounded-2xl border border-white/10 bg-[#0e0e12] shadow-2xl"
        onClick={(e) => e.stopPropagation()}
        role="dialog"
        aria-modal="true"
        aria-label={title}
      >
        <div className="flex items-center justify-between border-b border-white/10 px-5 py-4">
          <h2 className="text-lg font-semibold">{title}</h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close"
            className="rounded-lg border border-white/10 bg-white/5 px-3 py-1.5 text-lg leading-none text-neutral-300 hover:bg-white/10"
          >
            ×
          </button>
        </div>
        <div className="page overflow-y-auto no-scrollbar p-5">{children}</div>
      </div>
    </div>
  );
}

export function Badge({ status }) {
  const tones = {
    ACTIVE: 'bg-emerald-500/15 text-emerald-300',
    APPROVED: 'bg-emerald-500/15 text-emerald-300',
    FROZEN: 'bg-sky-500/15 text-sky-300',
    PENDING: 'bg-amber-500/15 text-amber-300',
    REQUESTED: 'bg-amber-500/15 text-amber-300',
    ISSUED: 'bg-violet-500/20 text-violet-300',
    VERIFIED: 'bg-violet-500/20 text-violet-300',
    BLOCKED: 'bg-red-500/15 text-red-300',
    REJECTED: 'bg-red-500/15 text-red-300',
    VERIFICATION_FAILED: 'bg-red-500/15 text-red-300',
    Saving: 'bg-violet-500/20 text-violet-300',
    Current: 'bg-sky-500/15 text-sky-300',
    SAVINGS: 'bg-violet-500/20 text-violet-300',
    CURRENT: 'bg-sky-500/15 text-sky-300',
    COMPLETED: 'bg-emerald-500/15 text-emerald-300',
    FAILED: 'bg-red-500/15 text-red-300',
  };
  return (
    <span className={`rounded-full px-3 py-1 text-xs font-medium ${tones[status] || 'bg-white/10 text-neutral-300'}`}>
    <span className="mr-1.5 inline-block h-1.5 w-1.5 rounded-full bg-current" />
      {status?.replaceAll('_', ' ')}
    </span>
  );
}

export function BankCard({ number, name, expiry, float=true }) {
  return (
    <div className="[perspective:1000px]">
        <div className={`${float ? 'bank-card ' : ''}relative mx-auto flex aspect-[1.6] w-full max-w-sm flex-col justify-between overflow-hidden rounded-2xl border border-white/15 bg-gradient-to-br from-[#1a1a22] via-[#2a1248] to-[#c026d3] p-6 text-white shadow-2xl shadow-purple-900/50`}>
        <div className="absolute -right-10 -top-10 h-44 w-44 rounded-full border-[24px] border-white/10" />
        <div className="flex justify-between text-sm font-semibold tracking-widest">
          <span>Credora</span><span>DEBIT</span>
        </div>
        <div className="h-8 w-11 rounded-md bg-gradient-to-br from-amber-200 to-amber-500" />
        <span className="font-mono text-lg tracking-widest">{number}</span>
        <div className="flex justify-between text-sm uppercase">
          <span>{name}</span>
          <span>{expiry ? `${expiry.slice(5, 7)}/${expiry.slice(2, 4)}` : '--/--'}</span>
        </div>
      </div>
    </div>
  );
}