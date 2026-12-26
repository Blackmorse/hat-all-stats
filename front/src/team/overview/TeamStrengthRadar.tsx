import {
    Box, ButtonBase, Stack, ToggleButton, ToggleButtonGroup, Typography, useTheme,
} from '@mui/material';
import { useState } from 'react';
import { Card } from 'react-bootstrap';
import { useTranslation } from 'react-i18next';
import { PolarAngleAxis, PolarGrid, PolarRadiusAxis, Radar, RadarChart, ResponsiveContainer, Tooltip } from 'recharts';
import ExecutableComponent from '../../common/sections/HookExecutableComponent';
import { getTeamStrengthRadar } from '../../rest/clients/TeamStatsClient';
import type RadarData from '../../rest/models/team/TeamStrengthRadar';
import type TeamLevelDataProps from '../TeamLevelDataProps';

const metrics = ['attack', 'defense', 'midfield'] as const;
type Window = 'seasonAverage' | 'latestRound';
type RatingScale = 'linear' | 'log';
type RatingKey = keyof RadarData['seasonAverage'];

function StrengthComparison({ data, team }: { data: RadarData; team: TeamLevelDataProps }) {
    const { t, i18n } = useTranslation();
    const { palette } = useTheme();
    const [window, setWindow] = useState<Window>('seasonAverage');
    const [ratingScale, setRatingScale] = useState<RatingScale>('log');
    const [hiddenRatings, setHiddenRatings] = useState(() => new Set<RatingKey>());
    const selected = data[window];
    const ratings = [
        { key: 'division', label: t('team_radar.division_average'), color: palette.text.secondary, dash: '2 3' },
        { key: 'series', label: t('team_radar.series_average'), color: palette.success.main, dash: '7 2 2 2' },
        { key: 'leader', label: [t('team_radar.series_leader'), data.leaderName].filter(Boolean).join(' · '),
            color: palette.warning.main, dash: '6 3' },
        { key: 'club', label: team.teamName(), color: palette.primary.main, dash: undefined },
    ] as const;
    const availableRatings = ratings.filter(({ key }) => selected[key]);
    const visibleRatings = availableRatings.filter(({ key }) => !hiddenRatings.has(key));
    const chartData = metrics.map(metric => ({
        label: t(`table.${metric}`),
        club: selected.club?.[metric],
        division: selected.division?.[metric],
        series: selected.series?.[metric],
        leader: selected.leader?.[metric],
    }));
    const values = [data.seasonAverage, data.latestRound].flatMap(comparison =>
        ratings.flatMap(({ key }) => {
            const profile = comparison[key];
            return profile ? metrics.map(metric => profile[metric]) : [];
        })
    );
    const minRating = values.length ? Math.min(...values) : 0;
    const maxRating = values.length ? Math.max(...values) : 0;
    // Keep the same bounds in both windows, with room around the observed ratings.
    const padding = Math.max(1, (maxRating - minRating) * 0.1);
    const axisMin = Math.max(0, Math.floor(minRating - padding));
    const axisMax = Math.ceil(maxRating + padding);
    // Use the zero-safe logarithmic variant when the zoomed domain includes zero.
    const radiusScale = ratingScale === 'log' && axisMin === 0 ? 'symlog' : ratingScale;
    const numberFormat = new Intl.NumberFormat(i18n.resolvedLanguage, { maximumFractionDigits: 1 });

    function toggleRating(key: RatingKey) {
        setHiddenRatings(current => {
            const next = new Set(current);
            if (next.has(key)) next.delete(key);
            else next.add(key);
            return next;
        });
    }

    if (data.round === undefined) {
        return <Typography variant="body2" color="text.secondary">{t('team_header.no_matches')}</Typography>;
    }

    return <Stack spacing={1.5}>
        <Stack direction="row" useFlexGap spacing={1} sx={{ flexWrap: 'wrap' }}>
            <ToggleButtonGroup
                size="small"
                exclusive
                value={window}
                onChange={(_, value: Window | null) => { if (value !== null) setWindow(value); }}
                aria-label={t('team_radar.window')}
                sx={{ '& .MuiToggleButton-root': { textTransform: 'none' } }}
            >
                <ToggleButton value="seasonAverage">{t('team_radar.season_average')}</ToggleButton>
                <ToggleButton value="latestRound">{t('team_radar.latest_round')}</ToggleButton>
            </ToggleButtonGroup>
            <ToggleButtonGroup
                size="small"
                exclusive
                value={ratingScale}
                onChange={(_, value: RatingScale | null) => { if (value !== null) setRatingScale(value); }}
                aria-label={t('team_radar.rating_scale')}
                sx={{ '& .MuiToggleButton-root': { textTransform: 'none' } }}
            >
                <ToggleButton value="log">{t('team_radar.logarithmic')}</ToggleButton>
                <ToggleButton value="linear">{t('team_radar.linear')}</ToggleButton>
            </ToggleButtonGroup>
        </Stack>
        <Typography variant="body2" color="text.secondary">
            {t(window === 'seasonAverage' ? 'team_radar.season_span' : 'team_radar.round_span', {
                season: data.season + team.seasonOffset(), round: data.round,
            })}
        </Typography>
        {availableRatings.length ? <Box sx={{
            display: 'grid',
            gridTemplateColumns: { xs: 'minmax(0, 1fr)', md: 'minmax(0, 1fr) minmax(0, 12rem)' },
            alignItems: 'center',
            width: '100%',
            maxWidth: 1160,
            alignSelf: 'center',
        }}>
            <Box sx={{
                height: { xs: 360, sm: 500, lg: 600 },
                // Trim the space below the triangle without shrinking the plot.
                mb: { md: '-135px', lg: '-155px' },
            }}>
                <ResponsiveContainer width="100%" height="100%">
                    <RadarChart
                        data={chartData}
                        innerRadius="10%"
                        outerRadius="82%"
                        margin={{ top: 5, right: 24, bottom: 5, left: 24 }}
                        accessibilityLayer
                        aria-label={t('team_radar.title')}
                    >
                        <PolarGrid />
                        <PolarAngleAxis dataKey="label" tick={{ fill: palette.text.primary, fontSize: 12 }} />
                        <PolarRadiusAxis
                            domain={[axisMin, axisMax]}
                            scale={radiusScale}
                            allowDataOverflow
                            tickCount={5}
                            tickFormatter={value => numberFormat.format(value)}
                            tick={{ fill: palette.text.secondary, fontSize: 11 }}
                        />
                        <Tooltip
                            formatter={value => typeof value === 'number' ? numberFormat.format(value) : value}
                            contentStyle={{ backgroundColor: palette.background.paper, borderColor: palette.divider }}
                            labelStyle={{ color: palette.text.primary, fontWeight: 600 }}
                        />
                        {visibleRatings.map(({ key, label, color, dash }) => <Radar
                            key={key}
                            dataKey={key}
                            name={label}
                            stroke={color}
                            strokeWidth={2}
                            strokeDasharray={dash}
                            fill={color}
                            fillOpacity={key === 'club' ? 0.14 : 0}
                            dot={{ r: 3, fill: color, stroke: palette.background.paper, strokeWidth: 1 }}
                            isAnimationActive={false}
                        />)}
                    </RadarChart>
                </ResponsiveContainer>
            </Box>
            <Stack component="ul" sx={{
                justifySelf: { xs: 'center', md: 'start' }, m: 0, p: 0, listStyle: 'none',
                // On narrow screens, tuck the legend into the empty space below the triangle.
                mt: { xs: '-84px', sm: '-118px', md: 0 },
            }}>
                {[...availableRatings].reverse().map(({ key, label, color, dash }) => {
                    const shown = !hiddenRatings.has(key);
                    return <Box component="li" key={key}>
                        <ButtonBase
                            aria-pressed={shown}
                            onClick={() => toggleRating(key)}
                            sx={{
                                width: '100%', justifyContent: 'flex-start', gap: 0.75, py: 0.375, px: 0.5,
                                borderRadius: 1, textAlign: 'start',
                                color: shown ? 'text.primary' : 'text.secondary',
                                '&:hover': { bgcolor: 'action.hover' },
                                '&.Mui-focusVisible': { outline: '2px solid', outlineColor: 'primary.main' },
                            }}
                        >
                            <Box component="svg" aria-hidden="true" width={24} height={2} sx={{ flexShrink: 0, opacity: shown ? 1 : 0.45 }}>
                                <line x1={0} y1={1} x2={24} y2={1} stroke={color} strokeWidth={2} strokeDasharray={dash} />
                            </Box>
                            <Typography variant="caption" sx={{ textDecoration: shown ? 'none' : 'line-through' }}>
                                {label}
                            </Typography>
                        </ButtonBase>
                    </Box>;
                })}
            </Stack>
        </Box> : <Typography variant="body2" color="text.secondary">{t('team_radar.no_ratings')}</Typography>}
        <Typography variant="caption" color="text.secondary">
            {t('team_radar.scale')} {t('team_radar.zoomed_scale')}
        </Typography>
    </Stack>;
}

export default function TeamStrengthRadar({ team }: { team: TeamLevelDataProps }) {
    const { t } = useTranslation();

    return <Card as="section" className="shadow-sm">
        <Card.Header as="h2" className="lead mb-0">{t('team_radar.title')}</Card.Header>
        <Box className="card-body" sx={{
            '& .blur': { position: 'static', height: 'auto', background: 'none' },
            '& .blur_loader': { position: 'static', transform: 'none' },
        }}>
            <ExecutableComponent<number, RadarData, RadarData | undefined>
                key={team.teamId()}
                initialRequest={team.teamId()}
                executeRequest={getTeamStrengthRadar}
                responseToState={data => data}
                content={({ currentState: data }) => data ? <StrengthComparison data={data} team={team} /> : <></>}
            />
        </Box>
    </Card>;
}
