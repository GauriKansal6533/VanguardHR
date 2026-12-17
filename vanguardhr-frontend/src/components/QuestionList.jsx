import { useState } from 'react';
import apiClient from '../api/client';
import './QuestionList.css';

// Shows the questions, or the state they are in: still being written, or failed with a retry button.
export default function QuestionList({ evaluation, onChange, listClassName }) {
  const [retrying, setRetrying] = useState(false);
  const [error, setError] = useState('');

  const questions = evaluation.generatedQuestions ?? [];

  const retry = async () => {
    setError('');
    setRetrying(true);
    try {
      const response = await apiClient.post(`/evaluations/${evaluation.id}/questions/retry`);
      onChange?.(response.data);
    } catch {
      setError('The retry could not be started. Try again.');
    } finally {
      setRetrying(false);
    }
  };

  if (evaluation.questionsStatus === 'PENDING') {
    return (
      <p className="questions-note">
        Writing the interview questions. A notification will appear when they are ready.
      </p>
    );
  }

  if (evaluation.questionsStatus === 'FAILED') {
    return (
      <div>
        <p className="questions-note">The interview questions could not be generated.</p>
        <button type="button" className="btn btn-small" disabled={retrying} onClick={retry}>
          {retrying ? 'Starting again' : 'Try again'}
        </button>
        {error && <p className="questions-note">{error}</p>}
      </div>
    );
  }

  if (questions.length === 0) {
    return <p className="questions-note">No questions are available for this evaluation.</p>;
  }

  return (
    <ol className={listClassName}>
      {questions.map((question, index) => <li key={index}>{question}</li>)}
    </ol>
  );
}