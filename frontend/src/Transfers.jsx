import { useState } from 'react';
import SelfTransfer from './TransferPage.jsx';
import NeftForm from './NeftForm.jsx';
import { gradient } from './ui.jsx';

export default function Transfers() {
  const [tab, setTab] = useState('self');
  return (
    <div className="space-y-5">
      <div className="flex gap-2">
        {[['self', 'Self'], ['neft', 'NEFT']].map(([id, label]) => (
          <button key={id} onClick={() => setTab(id)}
            className={`rounded-full px-5 py-2 text-sm ${tab === id ? gradient : 'bg-white/5'}`}>
            {label}
          </button>
        ))}
      </div>
      {tab === 'self' ? <SelfTransfer /> : <NeftForm />}
    </div>
  );
}