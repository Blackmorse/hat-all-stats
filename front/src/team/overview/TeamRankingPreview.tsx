import { Box, CircularProgress, Table, TableBody, TableCell, TableContainer, TableHead, TableRow, Typography } from '@mui/material';
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import type RankingParameters from '../../common/ranking/RankingParameters';
import { getOldestTeams, getTeamPowerRatings, getTeamRatings } from '../../rest/Client';
import { getTeamHatstats, getTeamSalaryTSI } from '../../rest/clients/TeamStatsClient';
import type DivisionLevelRequest from '../../rest/models/request/DivisionLevelRequest';
import type LeagueRequest from '../../rest/models/request/LeagueRequest';
import type RestTableData from '../../rest/models/RestTableData';
import { SortingDirection, StatsTypeEnum, type default as StatisticsParameters } from '../../rest/models/StatisticsParameters';
import type TeamHatstats from '../../rest/models/team/TeamHatstats';
import type { RoundPosition, StrengthMetric } from '../../rest/models/team/TeamOverviewHeader';
import type TeamSortingKey from '../../rest/models/team/TeamSortingKey';
import type TeamLevelDataProps from '../TeamLevelDataProps';

const pageSize = 16;

export type PreviewMetric = StrengthMetric | 'founded_date';

interface PreviewRow {
    teamSortingKey: TeamSortingKey;
    value: number;
}

const matchRatingValues = {
    hatstats: (row: TeamHatstats) => row.hatStats,
    attack: (row: TeamHatstats) => row.attack,
    defense: (row: TeamHatstats) => row.defense,
    midfield: (row: TeamHatstats) => row.midfield * 3,
    loddar_stats: (row: TeamHatstats) => row.loddarStats,
};

function loadRankingPage(
    scope: LeagueRequest | DivisionLevelRequest,
    parameters: StatisticsParameters,
    metric: PreviewMetric,
    receive: (rows: PreviewRow[]) => void,
) {
    const readValue = <T extends { teamSortingKey: TeamSortingKey }>(value: (row: T) => number) =>
        (_status: unknown, data?: RestTableData<T>) =>
            receive(data?.entities.map(row => ({ teamSortingKey: row.teamSortingKey, value: value(row) })) ?? []);

    switch (metric) {
        case 'tsi': return getTeamSalaryTSI(scope, parameters, false, false, readValue(row => row.tsi));
        case 'rating': return getTeamRatings(scope, parameters, readValue(row => row.rating));
        case 'power_rating': return getTeamPowerRatings(scope, parameters, readValue(row => row.powerRating));
        case 'founded_date': return getOldestTeams(scope, parameters, readValue(row => new Date(row.foundedDate).getTime()));
        default: return getTeamHatstats(scope, parameters, readValue(matchRatingValues[metric]));
    }
}

export default function TeamRankingPreview({ team, snapshot: { season, round, position }, divisionLevel, metric, ranking }: {
    team: TeamLevelDataProps;
    snapshot: RoundPosition;
    divisionLevel?: number;
    metric: PreviewMetric;
    ranking: RankingParameters;
}) {
    const { t } = useTranslation();
    const leagueId = team.leagueId();
    const page = Math.floor((position - 1) / pageSize);
    const [result, setResult] = useState<{ rows: PreviewRow[]; offset: number } | null>();
    const sortingField = ranking.sortingField;

    useEffect(() => {
        let active = true;
        const scope: LeagueRequest | DivisionLevelRequest = divisionLevel === undefined
            ? { type: 'LeagueRequest', leagueId }
            : { type: 'DivisionLevelRequest', leagueId, divisionLevel };
        const parameters = {
            page, pageSize, season,
            sortingField,
            sortingDirection: SortingDirection.DESC,
            statsType: { statType: StatsTypeEnum.ROUND, roundNumber: round },
        };
        loadRankingPage(scope, parameters, metric, rows => {
            if (!active) return;
            if (!rows.length) {
                setResult(null);
                return;
            }
            const offset = page * pageSize;
            if (rows.length === pageSize || page === 0) {
                setResult({ rows, offset });
                return;
            }
            // Fill a short last page with the immediately preceding ranks.
            loadRankingPage(scope, { ...parameters, page: page - 1 }, metric, previous => {
                if (!active) return;
                const preceding = previous.slice(-(pageSize - rows.length));
                setResult({ rows: [...preceding, ...rows], offset: offset - preceding.length });
            });
        });
        return () => { active = false; };
    }, [divisionLevel, leagueId, metric, page, round, season, sortingField]);

    return <Box>
        <Typography component="div" variant="caption" sx={{ px: 1, py: 0.5, fontWeight: 600 }}>
            {t('team_header.snapshot', { season: season + team.seasonOffset(), round })}
        </Typography>
        {result === undefined ? <CircularProgress size={18} sx={{ m: 1 }} /> : result === null
            ? <Typography variant="caption" sx={{ px: 1 }}>{t('team_header.no_rankings')}</Typography>
            : <TableContainer sx={{ maxHeight: 'min(440px, 65vh)' }}>
                <Table stickyHeader size="small" sx={{
                    '& .MuiTableCell-root': { py: 0.25, px: 0.75, fontSize: '0.75rem' },
                    '& .MuiTableCell-head': { bgcolor: 'background.paper', fontWeight: 600 },
                }}>
                    <TableHead>
                        <TableRow>
                            <TableCell align="right">{t('table.position_abbr')}</TableCell>
                            <TableCell>{t('table.team')}</TableCell>
                            <TableCell>{t('table.league')}</TableCell>
                            <TableCell align="right">{ranking.title}</TableCell>
                        </TableRow>
                    </TableHead>
                    <TableBody>
                        {result.rows.map((row, index) => <TableRow key={row.teamSortingKey.teamId}
                            selected={row.teamSortingKey.teamId === team.teamId()}>
                            <TableCell align="right">{result.offset + index + 1}</TableCell>
                            <TableCell component="th" scope="row">{row.teamSortingKey.teamName}</TableCell>
                            <TableCell>{row.teamSortingKey.leagueUnitName}</TableCell>
                            <TableCell align="right">{ranking.formatter(row.value)}</TableCell>
                        </TableRow>)}
                    </TableBody>
                </Table>
            </TableContainer>}
    </Box>;
}
