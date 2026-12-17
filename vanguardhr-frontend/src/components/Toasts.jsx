import { useNotifications } from '../notifications/NotificationContext';
import './Toasts.css';

export default function Toasts() {
  const { toasts, dismiss } = useNotifications();
  if (toasts.length === 0) return null;

  return (
    <div className="toast-stack" role="status" aria-live="polite">
      {toasts.map((toast) => (
        <div key={toast.id} className={'toast toast-' + toast.level}>
          <span>{toast.message}</span>
          <button type="button" className="toast-close" onClick={() => dismiss(toast.id)} aria-label="Dismiss notification">
            Close
          </button>
        </div>
      ))}
    </div>
  );
}