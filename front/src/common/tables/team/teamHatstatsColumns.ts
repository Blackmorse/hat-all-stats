import type { TFunction } from 'i18next';
import type TeamHatstats from '../../../rest/models/team/TeamHatstats';
import { loddarStats } from '../../Formatters';
import type TableColumn from '../TableColumn';

export function teamHatstatsColumns(t: TFunction): TableColumn<TeamHatstats>[] {
    return [
        {
            columnHeader: { title: t('table.hatstats'), sortingField: 'hatstats' },
            columnValue: { provider: row => row.hatStats.toString(), center: true },
        },
        {
            columnHeader: { title: t('table.midfield'), sortingField: 'midfield' },
            columnValue: { provider: row => (row.midfield * 3).toString(), center: true },
        },
        {
            columnHeader: { title: t('table.defense'), sortingField: 'defense' },
            columnValue: { provider: row => row.defense.toString(), center: true },
        },
        {
            columnHeader: { title: t('table.attack'), sortingField: 'attack' },
            columnValue: { provider: row => row.attack.toString(), center: true },
        },
        {
            columnHeader: { title: t('table.loddar_stats'), sortingField: 'loddar_stats' },
            columnValue: { provider: row => loddarStats(row.loddarStats), center: true },
        },
    ];
}
