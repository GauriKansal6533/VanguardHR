import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import apiClient from '../api/client';
import ActivityFeed from '../components/ActivityFeed';
import { useEventVersion } from '../notifications/NotificationContext';
import { STAGES } from '../constants/stages';
import '../styles/DataPage.css';
import './Pipeline.css';

export default function Pipeline() {
  const [evaluations, setEvaluations] = useState([]);
  const [jobProfiles, setJobProfiles] = useState([]);
  const [loaded, setLoaded] = useState(false);
  const [jobFilter, setJobFilter] = useState('ALL');
  const [draggingId, setDraggingId] = useState(null);
  const [overStage, setOverStage] = useState(null);
  const [message, setMessage] = useState('');
  const [activityVersion, setActivityVersion] = useState(0);
  const eventVersion = useEventVersion();

  useEffect(() => {
    let ignore = false;
    async function load() {
      try {
        const [evalRes, jobRes] = await Promise.all([
          apiClient.get('/evaluations'),
          apiClient.get('/job-profiles'),
        ]);
        if (!ignore) {
          setEvaluations(evalRes.data);
          setJobProfiles(jobRes.data);
        }
      } catch {
        if (!ignore) setMessage('The pipeline could not be loaded. Check that the backend is running.');
      } finally {
        if (!ignore) setLoaded(true);
      }
    }
    load();
    return () => { ignore = true; };
  }, [eventVersion]);

  const byStage = useMemo(() => {
    const groups = Object.fromEntries(STAGES.map((stage) => [stage.value, []]));
    evaluations
      .filter((e) => jobFilter === 'ALL' || String(e.jobProfileId) === jobFilter)
      .forEach((e) => {
        if (groups[e.status]) groups[e.status].push(e);
      });
    Object.values(groups).forEach((list) => list.sort((a, b) => b.matchScore - a.matchScore));
    return groups;
  }, [evaluations, jobFilter]);

  // Updates the board at once, then confirms with the server and rolls back if it fails.
  const moveTo = async (evaluationId, stage) => {
    const current = evaluations.find((e) => e.id === evaluationId);
    if (!current || current.status === stage) return;

    setMessage('');
    const previousStatus = current.status;
    setEvaluations((prev) => prev.map((e) => (e.id === evaluationId ? { ...e, status: stage } : e)));

    try {
      const response = await apiClient.put(`/evaluations/${evaluationId}`, { status: stage });
      setEvaluations((prev) => prev.map((e) => (e.id === evaluationId ? response.data : e)));
      setActivityVersion((v) => v + 1);
    } catch {
      setEvaluations((prev) => prev.map((e) => (e.id === evaluationId ? { ...e, status: previousStatus } : e)));
      setMessage(`${current.candidateName} could not be moved. Try again.`);
    }
  };

  const handleDrop = (event, stage) => {
    event.preventDefault();
    const id = Number(event.dataTransfer.getData('text/plain'));
    setDraggingId(null);
    setOverStage(null);
    if (id) moveTo(id, stage);
  };

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Pipeline</h1>
          <p className="page-note">Drag a card to another stage, or use the menu on the card.</p>
        </div>
        <select
          className="board-filter"
          value={jobFilter}
          onChange={(e) => setJobFilter(e.target.value)}
          aria-label="Filter by job profile"
        >
          <option value="ALL">All job profiles</option>
          {jobProfiles.map((j) => <option key={j.id} value={String(j.id)}>{j.title}</option>)}
        </select>
      </div>

      {message && <div className="form-error" role="alert">{message}</div>}

      {loaded && evaluations.length === 0 && !message && (
        <p className="empty-note">No evaluations yet. Run one from the Dashboard first.</p>
      )}

      <div className="board-scroll">
        <div className="board">
          {STAGES.map((stage) => {
            const list = byStage[stage.value];
            return (
              <section
                key={stage.value}
                className={'board-column' + (overStage === stage.value ? ' drop-target' : '')}
                aria-label={`${stage.label} stage`}
                onDragOver={(e) => {
                  e.preventDefault();
                  e.dataTransfer.dropEffect = 'move';
                  if (overStage !== stage.value) setOverStage(stage.value);
                }}
                onDragLeave={(e) => {
                  if (!e.currentTarget.contains(e.relatedTarget)) setOverStage(null);
                }}
                onDrop={(e) => handleDrop(e, stage.value)}
              >
                <header className="board-column-head">
                  <h2>{stage.label}</h2>
                  <span className="board-count">{list.length}</span>
                </header>

                <div className="board-cards">
                  {list.map((e) => {
                    const total = e.matchedSkills.length + e.missingSkills.length;
                    return (
                      <article
                        key={e.id}
                        className={'board-card' + (draggingId === e.id ? ' dragging' : '')}
                        draggable
                        onDragStart={(event) => {
                          event.dataTransfer.setData('text/plain', String(e.id));
                          event.dataTransfer.effectAllowed = 'move';
                          setDraggingId(e.id);
                        }}
                        onDragEnd={() => {
                          setDraggingId(null);
                          setOverStage(null);
                        }}
                      >
                        <div className="board-card-top">
                          <Link className="board-card-name" to={`/evaluations/${e.id}`} draggable={false}>
                            {e.candidateName}
                          </Link>
                          <span className="board-card-score">{Math.round(e.matchScore * 100)}%</span>
                        </div>
                        <div className="board-card-job">{e.jobProfileTitle}</div>
                        <div className="board-card-foot">
                          <span>{e.matchedSkills.length}/{total} skills</span>
                          <select
                            aria-label={`Move ${e.candidateName} to another stage`}
                            value={e.status}
                            onChange={(event) => moveTo(e.id, event.target.value)}
                          >
                            {STAGES.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
                          </select>
                        </div>
                      </article>
                    );
                  })}
                  {list.length === 0 && <p className="board-empty">Drop a card here</p>}
                </div>
              </section>
            );
          })}
        </div>
      </div>

      <section className="board-activity">
        <div className="board-activity-title">Recent activity</div>
        <ActivityFeed limit={12} version={activityVersion} emptyText="No activity yet." />
      </section>
    </div>
  );
}