import { Box, TableBody, TableCell, TableHead, TableRow, Typography } from '@mui/material';
import { useTranslation } from 'react-i18next';
import { RankingPreviewTable } from '../common/elements/RankingPreview';
import type { SeriesPlayerStats } from '../rest/models/leagueunit/SeriesOverview';

export interface RankingColumn {
    label: string;
    value: (player: SeriesPlayerStats) => string;
}

export default function SeriesPlayerRankingPreview({ label, players, columns, leaderId, maxHeight }: {
    label: string;
    players: SeriesPlayerStats[];
    columns: RankingColumn[];
    leaderId?: number;
    maxHeight?: string;
}) {
    const { t } = useTranslation();
    return <Box>
        <Typography component="div" variant="caption" sx={{ px: 1, py: 0.5, fontWeight: 600 }}>{label}</Typography>
        {players.length === 0
            ? <Typography component="div" variant="caption" sx={{ px: 1, pb: 0.5 }}>
                {t('team_header.no_rankings')}
            </Typography>
            : <RankingPreviewTable label={label} maxHeight={maxHeight}>
                <TableHead>
                    <TableRow>
                        <TableCell align="right">{t('table.position_abbr')}</TableCell>
                        <TableCell>{t('table.player')}</TableCell>
                        <TableCell>{t('series_overview.club')}</TableCell>
                        {columns.map(column => <TableCell key={column.label} align="right">{column.label}</TableCell>)}
                    </TableRow>
                </TableHead>
                <TableBody>
                    {players.map((player, index) => <TableRow key={player.playerId} selected={leaderId === player.playerId}>
                        <TableCell align="right">{index + 1}</TableCell>
                        <TableCell component="th" scope="row">{player.playerName}</TableCell>
                        <TableCell>{player.teamName}</TableCell>
                        {columns.map(column => <TableCell key={column.label} align="right">{column.value(player)}</TableCell>)}
                    </TableRow>)}
                </TableBody>
            </RankingPreviewTable>}
    </Box>;
}
