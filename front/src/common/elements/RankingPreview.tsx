import { Table, TableContainer, Tooltip } from '@mui/material';
import type { ReactElement, ReactNode } from 'react';

export function RankingPreview({ children, title, width = 680 }: {
    children: ReactElement;
    title: ReactNode;
    width?: number;
}) {
    return <Tooltip
        describeChild
        placement="bottom-start"
        enterDelay={300}
        slotProps={{ tooltip: { sx: {
            p: 0, width: `min(${width}px, calc(100vw - 32px))`, maxWidth: 'none', boxSizing: 'border-box',
            bgcolor: 'background.paper', color: 'text.primary', boxShadow: 6,
            border: 1, borderColor: 'divider',
        } } }}
        title={title}
    >{children}</Tooltip>;
}

export function RankingPreviewTable({ children, label, maxHeight = 'min(440px, 65vh)' }: {
    children: ReactNode;
    label?: string;
    maxHeight?: string;
}) {
    return <TableContainer sx={{ maxHeight }}>
        <Table aria-label={label} stickyHeader size="small" sx={{
            '& .MuiTableCell-root': { py: 0.25, px: 0.75, fontSize: '0.75rem' },
            '& .MuiTableCell-head': { bgcolor: 'background.paper', fontWeight: 600 },
        }}>
            {children}
        </Table>
    </TableContainer>;
}
