import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  ApiError,
  formatKes,
  type FeeItem,
  type FeeStatement,
  type Learner,
  type Receipt,
} from '@ramobo/shared';
import { api } from '../api';

interface Props {
  schoolId: string;
  learners: Learner[];
  canManage: boolean;
}

const METHODS = ['MPESA', 'CASH', 'BANK', 'PAYPAL', 'CHEQUE', 'OTHER'];

export default function FeesPanel({ schoolId, learners, canManage }: Props) {
  const [feeItems, setFeeItems] = useState<FeeItem[]>([]);
  const [payments, setPayments] = useState<Receipt[]>([]);
  const [statement, setStatement] = useState<FeeStatement | null>(null);
  const [selectedLearnerId, setSelectedLearnerId] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [lastReceipt, setLastReceipt] = useState<Receipt | null>(null);

  const [itemName, setItemName] = useState('');
  const [itemAmount, setItemAmount] = useState('');
  const [chargeLearnerId, setChargeLearnerId] = useState('');
  const [chargeDescription, setChargeDescription] = useState('');
  const [chargeAmount, setChargeAmount] = useState('');
  const [chargeFeeItemId, setChargeFeeItemId] = useState('');
  const [payLearnerId, setPayLearnerId] = useState('');
  const [payAmount, setPayAmount] = useState('');
  const [payMethod, setPayMethod] = useState('MPESA');
  const [payReference, setPayReference] = useState('');
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [items, recent] = await Promise.all([api.getFeeItems(schoolId), api.getPayments(schoolId)]);
      setFeeItems(items);
      setPayments(recent);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not load fee data.');
    } finally {
      setLoading(false);
    }
  }, [schoolId]);

  useEffect(() => {
    void load();
  }, [schoolId]);

  useEffect(() => {
    if (learners.length > 0 && !payLearnerId) setPayLearnerId(learners[0].id);
    if (learners.length > 0 && !chargeLearnerId) setChargeLearnerId(learners[0].id);
    if (learners.length > 0 && !selectedLearnerId) setSelectedLearnerId(learners[0].id);
  }, [learners, payLearnerId, chargeLearnerId, selectedLearnerId]);

  const openStatement = useCallback(
    async (learnerId: string) => {
      if (!learnerId) return;
      setError(null);
      try {
        setStatement(await api.getStatement(learnerId, schoolId));
      } catch (err) {
        setError(err instanceof ApiError ? err.message : 'Could not load the fee statement.');
      }
    },
    [schoolId],
  );

  useEffect(() => {
    if (selectedLearnerId) {
      void openStatement(selectedLearnerId);
    }
  }, [selectedLearnerId, openStatement]);

  async function createItem(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setSuccess(null);
    try {
      await api.createFeeItem({ name: itemName, amount: Number(itemAmount) }, schoolId);
      setSuccess(`Fee item ${itemName} created.`);
      setItemName('');
      setItemAmount('');
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not create the fee item.');
    } finally {
      setBusy(false);
    }
  }

  async function createCharge(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setSuccess(null);
    try {
      await api.createCharge(
        {
          learnerId: chargeLearnerId,
          feeItemId: chargeFeeItemId || null,
          description: chargeDescription,
          amount: Number(chargeAmount),
        },
        schoolId,
      );
      setSuccess('Fee charge added.');
      setChargeDescription('');
      setChargeAmount('');
      await openStatement(selectedLearnerId);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not add the charge.');
    } finally {
      setBusy(false);
    }
  }

  async function recordPayment(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setSuccess(null);
    setLastReceipt(null);
    try {
      const receipt = await api.recordPayment(
        {
          learnerId: payLearnerId,
          amount: Number(payAmount),
          method: payMethod,
          reference: payReference || undefined,
        },
        schoolId,
      );
      setLastReceipt(receipt);
      setSuccess(`Payment recorded. Receipt ${receipt.receiptNumber}.`);
      setPayAmount('');
      setPayReference('');
      await load();
      await openStatement(selectedLearnerId);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not record the payment.');
    } finally {
      setBusy(false);
    }
  }

  if (loading) {
    return <p className="muted">Loading fees…</p>;
  }

  return (
    <div className="stack-sections">
      {error && <div className="alert error">{error}</div>}
      {success && <div className="alert success">{success}</div>}
      {lastReceipt && (
        <div className="receipt-card">
          <div>
            <div className="eyebrow">Receipt {lastReceipt.receiptNumber}</div>
            <strong>{formatKes(lastReceipt.amount)}</strong> received via {lastReceipt.method}
            {lastReceipt.reference ? ` · ref ${lastReceipt.reference}` : ''}
          </div>
          <div className="sub">
            Allocated {formatKes(lastReceipt.allocated)}
            {lastReceipt.unallocated > 0 ? ` · Credit ${formatKes(lastReceipt.unallocated)}` : ''}
          </div>
          <ul className="sub-list">
            {lastReceipt.allocations.map((allocation) => (
              <li key={allocation.chargeId}>
                {allocation.chargeDescription}: {formatKes(allocation.amount)}
              </li>
            ))}
          </ul>
        </div>
      )}

      {canManage && (
        <div className="split-grid">
          <div className="panel inset">
            <div className="eyebrow">Fee items</div>
            <h2>Fee catalogue ({feeItems.length})</h2>
            {feeItems.length === 0 ? (
              <p className="muted">No fee items yet.</p>
            ) : (
              <ul className="item-list">
                {feeItems.map((item) => (
                  <li key={item.id}>
                    <div className="item-head">
                      <strong>{item.name}</strong>
                      <span className="meta-chip">{formatKes(item.amount)}</span>
                    </div>
                  </li>
                ))}
              </ul>
            )}
            <form className="stack-form" onSubmit={createItem}>
              <div className="two-col">
                <label className="field">
                  <span>Name</span>
                  <input value={itemName} onChange={(e) => setItemName(e.target.value)} required maxLength={120} />
                </label>
                <label className="field">
                  <span>Amount (KES)</span>
                  <input
                    type="number"
                    min={0}
                    step="0.01"
                    value={itemAmount}
                    onChange={(e) => setItemAmount(e.target.value)}
                    required
                  />
                </label>
              </div>
              <button className="button primary small" type="submit" disabled={busy}>
                Add fee item
              </button>
            </form>
          </div>

          <div className="panel inset">
            <div className="eyebrow">Record</div>
            <h2>Charge a learner</h2>
            <form className="stack-form" onSubmit={createCharge}>
              <label className="field">
                <span>Learner</span>
                <select value={chargeLearnerId} onChange={(e) => setChargeLearnerId(e.target.value)} required>
                  {learners.map((learner) => (
                    <option key={learner.id} value={learner.id}>
                      {learner.firstName} {learner.lastName} ({learner.admissionNumber})
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                <span>Fee item (optional)</span>
                <select value={chargeFeeItemId} onChange={(e) => setChargeFeeItemId(e.target.value)}>
                  <option value="">Custom charge</option>
                  {feeItems.map((item) => (
                    <option key={item.id} value={item.id}>
                      {item.name} · {formatKes(item.amount)}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                <span>Description</span>
                <input value={chargeDescription} onChange={(e) => setChargeDescription(e.target.value)} required maxLength={200} />
              </label>
              <label className="field">
                <span>Amount (KES)</span>
                <input
                  type="number"
                  min={0.01}
                  step="0.01"
                  value={chargeAmount}
                  onChange={(e) => setChargeAmount(e.target.value)}
                  required
                />
              </label>
              <button className="button primary small" type="submit" disabled={busy || learners.length === 0}>
                Add charge
              </button>
            </form>
          </div>
        </div>
      )}

      {canManage && (
        <div className="panel inset">
          <div className="eyebrow">Payments</div>
          <h2>Record a payment</h2>
          <form className="stack-form" onSubmit={recordPayment}>
            <div className="two-col">
              <label className="field">
                <span>Learner</span>
                <select value={payLearnerId} onChange={(e) => setPayLearnerId(e.target.value)} required>
                  {learners.map((learner) => (
                    <option key={learner.id} value={learner.id}>
                      {learner.firstName} {learner.lastName} ({learner.admissionNumber})
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                <span>Amount (KES)</span>
                <input
                  type="number"
                  min={0.01}
                  step="0.01"
                  value={payAmount}
                  onChange={(e) => setPayAmount(e.target.value)}
                  required
                />
              </label>
              <label className="field">
                <span>Method</span>
                <select value={payMethod} onChange={(e) => setPayMethod(e.target.value)}>
                  {METHODS.map((method) => (
                    <option key={method} value={method}>
                      {method}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                <span>Reference (M-Pesa code, receipt no…)</span>
                <input value={payReference} onChange={(e) => setPayReference(e.target.value)} maxLength={120} />
              </label>
            </div>
            <button className="button primary small" type="submit" disabled={busy || learners.length === 0}>
              Record payment &amp; issue receipt
            </button>
          </form>
        </div>
      )}

      <div className="panel inset">
        <div className="eyebrow">Statement</div>
        <h2>Learner fee account</h2>
        <label className="field" style={{ maxWidth: 420 }}>
          <span>Learner</span>
          <select value={selectedLearnerId} onChange={(e) => setSelectedLearnerId(e.target.value)}>
            {learners.map((learner) => (
              <option key={learner.id} value={learner.id}>
                {learner.firstName} {learner.lastName} ({learner.admissionNumber})
              </option>
            ))}
          </select>
        </label>
        {statement && (
          <>
            <div className="stat-grid" style={{ marginTop: '1rem' }}>
              <article className="stat-card">
                <span>Charged</span>
                <strong className="stat-text">{formatKes(statement.totalCharged)}</strong>
              </article>
              <article className="stat-card">
                <span>Paid</span>
                <strong className="stat-text">{formatKes(statement.totalPaid)}</strong>
              </article>
              <article className={`stat-card ${statement.balance > 0 ? 'accent' : ''}`}>
                <span>{statement.balance < 0 ? 'Credit' : 'Balance due'}</span>
                <strong className="stat-text">{formatKes(Math.abs(statement.balance))}</strong>
              </article>
            </div>
            <div className="split-grid">
              <div>
                <h3>Charges</h3>
                {statement.charges.length === 0 ? (
                  <p className="muted">No charges.</p>
                ) : (
                  <div className="table-wrap compact">
                    <table className="data-table">
                      <thead>
                        <tr>
                          <th>Description</th>
                          <th>Amount</th>
                          <th>Paid</th>
                          <th>Outstanding</th>
                        </tr>
                      </thead>
                      <tbody>
                        {statement.charges.map((charge) => (
                          <tr key={charge.id}>
                            <td>{charge.description}</td>
                            <td>{formatKes(charge.amount)}</td>
                            <td>{formatKes(charge.paid)}</td>
                            <td>{formatKes(charge.outstanding)}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
              <div>
                <h3>Payments</h3>
                {statement.payments.length === 0 ? (
                  <p className="muted">No payments.</p>
                ) : (
                  <div className="table-wrap compact">
                    <table className="data-table">
                      <thead>
                        <tr>
                          <th>Receipt</th>
                          <th>Method</th>
                          <th>Amount</th>
                        </tr>
                      </thead>
                      <tbody>
                        {statement.payments.map((payment) => (
                          <tr key={payment.id}>
                            <td>{payment.receiptNumber ?? '—'}</td>
                            <td>
                              {payment.method}
                              {payment.reference ? <div className="sub">{payment.reference}</div> : null}
                            </td>
                            <td>{formatKes(payment.amount)}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </div>
          </>
        )}
      </div>

      <div className="panel inset">
        <div className="eyebrow">Recent</div>
        <h2>Latest receipts ({payments.length})</h2>
        {payments.length === 0 ? (
          <p className="muted">No payments recorded yet.</p>
        ) : (
          <div className="table-wrap compact">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Receipt</th>
                  <th>Method</th>
                  <th>Reference</th>
                  <th>Amount</th>
                  <th>Date</th>
                </tr>
              </thead>
              <tbody>
                {payments.map((payment) => (
                  <tr key={payment.paymentId}>
                    <td>{payment.receiptNumber ?? '—'}</td>
                    <td>{payment.method}</td>
                    <td>{payment.reference ?? '—'}</td>
                    <td>{formatKes(payment.amount)}</td>
                    <td>{new Date(payment.paidAt).toLocaleDateString('en-KE')}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
