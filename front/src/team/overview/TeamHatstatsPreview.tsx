import { Box, CircularProgress, Table, TableBody, TableCell, TableContainer, TableHead, TableRow, Typography } from '@mui/material';
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { teamHatstatsColumns } from '../../common/tables/team/teamHatstatsColumns';
import { getTeamHatstats } from '../../rest/clients/TeamStatsClient';
import type DivisionLevelRequest from '../../rest/models/request/DivisionLevelRequest';
import type LeagueRequest from '../../rest/models/request/LeagueRequest';
import { SortingDirection, StatsTypeEnum } from '../../rest/models/StatisticsParameters';
import type TeamHatstats from '../../rest/models/team/TeamHatstats';
import type { RoundPosition } from '../../rest/models/team/TeamOverviewHeader';
import type TeamLevelDataProps from '../TeamLevelDataProps';

const pageSize = 16;

export default function TeamHatstatsPreview({ team, snapshot: { season, round, position }, divisionLevel }: {
    team: TeamLevelDataProps;
    snapshot: RoundPosition;
    divisionLevel?: number;
}) {
    const { t } = useTranslation();
    const leagueId = team.leagueId();
    const page = Math.floor((position - 1) / pageSize);
    const [result, setResult] = useState<{ rows: TeamHatstats[]; offset: number } | null>();

    useEffect(() => {
        let active = true;
        const scope: LeagueRequest | DivisionLevelRequest = divisionLevel === undefined
            ? { type: 'LeagueRequest', leagueId }
            : { type: 'DivisionLevelRequest', leagueId, divisionLevel };
        const parameters = {
            page, pageSize, season,
            sortingField: 'hatstats',
            sortingDirection: SortingDirection.DESC,
            statsType: { statType: StatsTypeEnum.ROUND, roundNumber: round },
        };
        getTeamHatstats(scope, parameters, (_status, data) => {
            if (!active) return;
            if (!data?.entities.length) {
                setResult(null);
                return;
            }
            const rows = data.entities;
            const offset = page * pageSize;
            if (rows.length === pageSize || page === 0) {
                setResult({ rows, offset });
                return;
            }
            // Fill a short last page with the immediately preceding ranks.
            getTeamHatstats(scope, { ...parameters, page: page - 1 }, (_previousStatus, previous) => {
                if (!active) return;
                const preceding = previous?.entities.slice(-(pageSize - rows.length)) ?? [];
                setResult({ rows: [...preceding, ...rows], offset: offset - preceding.length });
            });
        });
        return () => { active = false; };
    }, [divisionLevel, leagueId, page, round, season]);

    const columns = teamHatstatsColumns(t);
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
                            {columns.map(({ columnHeader }) => <TableCell key={columnHeader.sortingField} align="right">
                                {columnHeader.title}
                            </TableCell>)}
                        </TableRow>
                    </TableHead>
                    <TableBody>
                        {result.rows.map((row, index) => <TableRow key={row.teamSortingKey.teamId}
                            selected={row.teamSortingKey.teamId === team.teamId()}>
                            <TableCell align="right">{result.offset + index + 1}</TableCell>
                            <TableCell component="th" scope="row">{row.teamSortingKey.teamName}</TableCell>
                            <TableCell>{row.teamSortingKey.leagueUnitName}</TableCell>
                            {columns.map(({ columnHeader, columnValue }) => <TableCell key={columnHeader.sortingField} align="right">
                                {columnValue.provider(row, index)}
                            </TableCell>)}
                        </TableRow>)}
                    </TableBody>
                </Table>
            </TableContainer>}
    </Box>;
}
