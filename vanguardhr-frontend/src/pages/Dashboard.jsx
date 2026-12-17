import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import apiClient from '../api/client';
import StatCard from '../components/StatCard';
import CandidateTable from '../components/CandidateTable';
import EvaluationDrawer from '../components/EvaluationDrawer';
import RunEvaluation from '../components/RunEvaluation';
import { STAGES } from '../constants/stages';
import { useEventVersion } from '../notifications/NotificationContext';
import './Dashboard.css';

const MAX_COMPARE = 4;

const SORTS = {
  scoreDesc: { label: 'Highest score', compare: (a, b) => b.matchScore - a.matchScore },
  scoreAsc: { label: 'Lowest score', compare: (a, b) => a.matchScore - b.matchScore },
  newest: { label: 'Newest first', compare: (a, b) => new Date(b.createdAt) - new Date(a.createdAt) },
  name: { label: 'Candidate name', compare: (a, b) => a.candidateName.localeCompare(b.candidateName) },
};

const STATUS_FILTERS = [{ value: 'ALL', label: 'All stages' }, ...STAGES];

export default function Dashboard() {
  const navigate = useNavigate();
  const [evaluations, setEvaluations] = useState([]);
  const [candidates, setCandidates] = useState([]);
  const [jobProfiles, setJobProfiles] = useState([]);
  const [selectedId, setSelectedId] = useState(null);
  const [reloadKey, setReloadKey] = useState(0);
  const eventVersion = useEventVersion();

  const [query, setQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [jobFilter, setJobFilter] = useState('ALL');
  const [sortKey, setSortKey] = useState('scoreDesc');

  const [compareIds, setCompareIds] = useState([]);
  const [compareMessage, setCompareMessage] = useState('');

  useEffect(() => {
    let ignore = false;

    async function fetchData() {
      const [evalRes, candRes, jobRes] = await Promise.all([
        apiClient.get('/evaluations'),
        apiClient.get('/candidates'),
        apiClient.get('/job-profiles'),
      ]);
      if (!ignore) {
        setEvaluations(evalRes.data);
        setCandidates(candRes.data);
        setJobProfiles(jobRes.data);
      }
    }

    fetchData();
    return () => { ignore = true; };
  }, [reloadKey, eventVersion]);

  // The drawer always shows the latest copy of the selected evaluation.
  const selected = evaluations.find((e) => e.id === selectedId) ?? null;
  const setSelected = (evaluation) => setSelectedId(evaluation ? evaluation.id : null);

  const visible = useMemo(() => {
    const needle = query.trim().toLowerCase();
    return evaluations
      .filter((e) => statusFilter === 'ALL' || e.status === statusFilter)
      .filter((e) => jobFilter === 'ALL' || String(e.jobProfileId) === jobFilter)
      .filter((e) => !needle
        || e.candidateName.toLowerCase().includes(needle)
        || e.jobProfileTitle.toLowerCase().includes(needle))
      .sort(SORTS[sortKey].compare);
  }, [evaluations, query, statusFilter, jobFilter, sortKey]);

  const filtersActive = query !== '' || statusFilter !== 'ALL' || jobFilter !== 'ALL';

  const clearFilters = () => {
    setQuery('');
    setStatusFilter('ALL');
    setJobFilter('ALL');
  };

  const toggleCompare = (id) => {
    if (compareIds.includes(id)) {
      setCompareIds(compareIds.filter((x) => x !== id));
      setCompareMessage('');
      return;
    }
    if (compareIds.length >= MAX_COMPARE) {
      setCompareMessage(`You can compare up to ${MAX_COMPARE} candidates at a time.`);
      return;
    }
    setCompareMessage('');
    setCompareIds([...compareIds, id]);
  };

  const chosen = evaluations.filter((e) => compareIds.includes(e.id));
  const sameJob = new Set(chosen.map((e) => e.jobProfileId)).size <= 1;
  const canCompare = chosen.length >= 2 && sameJob;

  const avgScore = evaluations.length
    ? Math.round((evaluations.reduce((sum, e) => sum + e.matchScore, 0) / evaluations.length) * 100)
    : 0;
  const interviewingCount = evaluations.filter((e) => e.status === 'INTERVIEWING').length;

  const handleUpdated = (updated) => {
    setEvaluations((prev) => prev.map((e) => (e.id === updated.id ? updated : e)));
  };

  return (
    <div>
      <h1 style={{ marginBottom: 24 }}>Dashboard</h1>

      <div className="stat-row">
        <StatCard label="Total Candidates" value={candidates.length} />
        <StatCard label="Open Job Profiles" value={jobProfiles.length} />
        <StatCard label="Avg Match Score" value={avgScore + '%'} />
        <StatCard label="Interviewing" value={interviewingCount} />
      </div>

      <RunEvaluation
        candidates={candidates}
        jobProfiles={jobProfiles}
        onCreated={() => setReloadKey((k) => k + 1)}
      />

      <div className="filter-bar">
        <input
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Search by candidate or job"
          aria-label="Search evaluations"
        />
        <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} aria-label="Filter by stage">
          {STATUS_FILTERS.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
        </select>
        <select value={jobFilter} onChange={(e) => setJobFilter(e.target.value)} aria-label="Filter by job profile">
          <option value="ALL">All job profiles</option>
          {jobProfiles.map((j) => <option key={j.id} value={String(j.id)}>{j.title}</option>)}
        </select>
        <select value={sortKey} onChange={(e) => setSortKey(e.target.value)} aria-label="Sort evaluations">
          {Object.entries(SORTS).map(([key, sort]) => <option key={key} value={key}>{sort.label}</option>)}
        </select>
        {filtersActive && (
          <button type="button" className="btn btn-small" onClick={clearFilters}>Clear filters</button>
        )}
      </div>

      <p className="filter-count">Showing {visible.length} of {evaluations.length} evaluations</p>

      {compareIds.length > 0 && (
        <div className="compare-bar" role="status">
          <span>{compareIds.length} selected to compare</span>
          {!sameJob && <span className="compare-hint">Choose candidates evaluated for the same job profile.</span>}
          {compareMessage && <span className="compare-hint">{compareMessage}</span>}
          <button
            type="button"
            className="btn btn-primary btn-small"
            disabled={!canCompare}
            onClick={() => navigate(`/compare?ids=${compareIds.join(',')}`)}
          >
            Compare
          </button>
          <button type="button" className="btn btn-small" onClick={() => setCompareIds([])}>Clear</button>
        </div>
      )}

      {evaluations.length > 0 && visible.length === 0 ? (
        <p className="empty-note">No evaluations match these filters.</p>
      ) : (
        <CandidateTable
          evaluations={visible}
          onSelect={setSelected}
          selectedId={selected?.id}
          compareIds={compareIds}
          onToggleCompare={toggleCompare}
        />
      )}

      {evaluations.length === 0 && (
        <p className="empty-note">No evaluations yet. Use Run Evaluation above to create one.</p>
      )}

      <EvaluationDrawer
        key={selected?.id ?? 'none'}
        evaluation={selected}
        onClose={() => setSelected(null)}
        onUpdated={handleUpdated}
      />
    </div>
  );
}