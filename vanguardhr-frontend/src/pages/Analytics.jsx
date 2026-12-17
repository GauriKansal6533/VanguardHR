import { useEffect, useState } from 'react';
import {
  Bar, BarChart, CartesianGrid, LabelList, PolarAngleAxis, PolarGrid, PolarRadiusAxis,
  Radar, RadarChart, ResponsiveContainer, Tooltip, XAxis, YAxis,
} from 'recharts';
import apiClient from '../api/client';
import StatCard from '../components/StatCard';
import { useEventVersion } from '../notifications/NotificationContext';
import './Analytics.css';

const AXIS = { fill: 'var(--color-text-muted)', fontSize: 12 };
const TOOLTIP = {
  contentStyle: {
    background: 'var(--glass-bg-strong)',
    border: '1px solid var(--glass-border)',
    borderRadius: 10,
    color: 'var(--color-text)',
    fontSize: 12,
  },
  cursor: { fill: 'var(--color-hover)' },
  labelStyle: { color: 'var(--color-heading)' },
};

function ChartCard({ title, note, className = '', children }) {
  return (
    <section className={'chart-card ' + className}>
      <div className="chart-title">{title}</div>
      {note && <p className="chart-note">{note}</p>}
      {children}
    </section>
  );
}

function Heatmap({ skills, rows }) {
  if (rows.length === 0 || skills.length === 0) {
    return <p className="chart-empty">There are no missing skills to show yet.</p>;
  }
  return (
    <div className="heatmap-scroll">
      <table className="heatmap">
        <thead>
          <tr>
            <th>Job profile</th>
            {skills.map((skill) => <th key={skill}>{skill}</th>)}
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.jobTitle}>
              <th scope="row">
                {row.jobTitle}
                <span className="heat-sub">{row.evaluated} evaluated</span>
              </th>
              {skills.map((skill) => {
                const value = row.percentMissing[skill];
                if (value === undefined || value === null) {
                  return <td key={skill} className="heat-na">-</td>;
                }
                return (
                  <td
                    key={skill}
                    className="heat-cell"
                    style={{ backgroundColor: `color-mix(in srgb, var(--color-danger) ${Math.max(value, 6)}%, transparent)` }}
                  >
                    {value}%
                  </td>
                );
              })}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export default function Analytics() {
  const eventVersion = useEventVersion();
  const [data, setData] = useState(null);
  const [loadError, setLoadError] = useState(false);

  useEffect(() => {
    let ignore = false;
    async function load() {
      try {
        const response = await apiClient.get('/analytics');
        if (!ignore) setData(response.data);
      } catch {
        if (!ignore) setLoadError(true);
      }
    }
    load();
    return () => { ignore = true; };
  }, [eventVersion]);

  if (loadError) {
    return <p className="empty-note">The analytics could not be loaded. Check that the backend is running.</p>;
  }
  if (!data) {
    return <p className="empty-note">Loading analytics.</p>;
  }
  if (data.totalEvaluations === 0) {
    return (
      <div>
        <h1>Analytics</h1>
        <p className="empty-note">There are no evaluations yet. Run some from the Dashboard first.</p>
      </div>
    );
  }

  const funnelData = data.funnel.map((step) => ({ ...step, text: `${step.count} (${step.percentOfApplied}%)` }));
  const radarData = [...data.skills].slice(0, 8).map((s) => ({ skill: s.skill, percentMatched: s.percentMatched }));
  const distribution = [...data.skills].sort((a, b) => b.matched - a.matched).slice(0, 10);

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Analytics</h1>
          <p className="page-note">How candidates move through hiring, and where the talent gaps are.</p>
        </div>
      </div>

      <div className="stat-row">
        <StatCard label="Candidates" value={data.totalCandidates} />
        <StatCard label="Evaluations" value={data.totalEvaluations} />
        <StatCard label="In the pipeline" value={data.activePipeline} />
        <StatCard label="Hired" value={data.hired} />
        <StatCard
          label="Avg days to hire"
          value={data.averageDaysToHire === null ? 'None yet' : data.averageDaysToHire}
        />
      </div>

      <div className="analytics-grid">
        <ChartCard
          title="Recruitment funnel"
          note={`Based on each candidate's current stage. ${data.rejected} rejected candidates are not counted past Applied.`}
        >
          <ResponsiveContainer width="100%" height={280}>
            <BarChart data={funnelData} layout="vertical" margin={{ top: 4, right: 96, bottom: 4, left: 8 }}>
              <CartesianGrid stroke="var(--color-border)" horizontal={false} />
              <XAxis type="number" hide />
              <YAxis type="category" dataKey="label" tick={AXIS} width={100} axisLine={false} tickLine={false} />
              <Tooltip {...TOOLTIP} />
              <Bar dataKey="count" name="Candidates" fill="var(--color-accent)" radius={[0, 6, 6, 0]} isAnimationActive={false}>
                <LabelList dataKey="text" position="right" style={{ fill: 'var(--color-heading)', fontSize: 12 }} />
              </Bar>
            </BarChart>
          </ResponsiveContainer>
        </ChartCard>

        <ChartCard
          title="Time to hire"
          note="Days from evaluation to the move into Hired, by job profile."
        >
          {data.daysToHireByJob.length === 0 ? (
            <p className="chart-empty">No candidate has been hired yet.</p>
          ) : (
            <ResponsiveContainer width="100%" height={280}>
              <BarChart data={data.daysToHireByJob} margin={{ top: 16, right: 12, bottom: 4, left: 0 }}>
                <CartesianGrid stroke="var(--color-border)" vertical={false} />
                <XAxis dataKey="jobTitle" tick={AXIS} axisLine={false} tickLine={false} />
                <YAxis tick={AXIS} axisLine={false} tickLine={false} width={36} />
                <Tooltip {...TOOLTIP} formatter={(value) => [`${value} days`, 'Average']} />
                <Bar dataKey="averageDays" fill="var(--color-accent)" radius={[6, 6, 0, 0]} isAnimationActive={false}>
                  <LabelList dataKey="averageDays" position="top" style={{ fill: 'var(--color-heading)', fontSize: 12 }} />
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          )}
        </ChartCard>

        <ChartCard
          title="Talent pool strength"
          note="For the most requested skills, the share of candidates who have each one."
        >
          <ResponsiveContainer width="100%" height={300}>
            <RadarChart data={radarData} outerRadius="70%">
              <PolarGrid stroke="var(--color-border)" />
              <PolarAngleAxis dataKey="skill" tick={AXIS} />
              <PolarRadiusAxis angle={90} domain={[0, 100]} tick={AXIS} axisLine={false} />
              <Radar
                dataKey="percentMatched"
                stroke="var(--color-accent)"
                fill="var(--color-accent)"
                fillOpacity={0.25}
                isAnimationActive={false}
              />
              <Tooltip {...TOOLTIP} formatter={(value) => [`${value}% of candidates`, 'Have it']} />
            </RadarChart>
          </ResponsiveContainer>
        </ChartCard>

        <ChartCard
          title="Skill distribution"
          note="How many evaluated candidates match each skill."
        >
          <ResponsiveContainer width="100%" height={300}>
            <BarChart data={distribution} layout="vertical" margin={{ top: 4, right: 24, bottom: 4, left: 8 }}>
              <CartesianGrid stroke="var(--color-border)" horizontal={false} />
              <XAxis type="number" tick={AXIS} axisLine={false} tickLine={false} />
              <YAxis type="category" dataKey="skill" tick={AXIS} width={110} axisLine={false} tickLine={false} />
              <Tooltip {...TOOLTIP} formatter={(value) => [`${value} candidates`, 'Match']} />
              <Bar dataKey="matched" fill="var(--color-accent)" radius={[0, 6, 6, 0]} isAnimationActive={false} />
            </BarChart>
          </ResponsiveContainer>
        </ChartCard>

        <ChartCard
          className="span-2"
          title="Missing skills heatmap"
          note="Share of evaluated candidates missing each skill, per job profile. A darker cell is a bigger talent gap. A dash means the job does not ask for that skill."
        >
          <Heatmap skills={data.heatmapSkills} rows={data.heatmap} />
        </ChartCard>
      </div>
    </div>
  );
}