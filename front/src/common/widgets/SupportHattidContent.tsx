import { useEffect, useState } from 'react'
import { ProgressBar, Spinner } from 'react-bootstrap'
import { useTranslation } from 'react-i18next'
import { monthDonations } from '../../rest/clients/DonationsClient'
import { DonationsProgress } from '../../rest/models/DonationsProgress'
import './SupportHattid.css'

const BUY_ME_A_COFFEE_URL = 'https://www.buymeacoffee.com/hattid'

// One request per page load: the popover remounts this content on every opening
let donationsRequest: Promise<DonationsProgress | undefined> | undefined = undefined

function loadDonations(): Promise<DonationsProgress | undefined> {
    if (donationsRequest === undefined) {
        donationsRequest = monthDonations().catch(e => {
            // Retry on the next opening
            donationsRequest = undefined
            throw e
        })
    }
    return donationsRequest
}

type LoadState = 'loading' | 'loaded' | 'failed'

// Why Hattid needs donations, this month's progress and the Buy Me a Coffee link.
// Used in the header's "Help Hattid" popover and on the About page
const SupportHattidContent = () => {
    const { t, i18n } = useTranslation()
    const [loadState, setLoadState] = useState<LoadState>('loading')
    const [progress, setProgress] = useState<DonationsProgress | undefined>(undefined)

    useEffect(() => {
        let active = true
        loadDonations()
            .then(p => {
                if (active) {
                    setProgress(p)
                    setLoadState('loaded')
                }
            })
            .catch(() => { if (active) setLoadState('failed') })
        return () => { active = false }
    }, [])

    function money(value: number, currency: string): string {
        const fractionDigits = Number.isInteger(value) ? 0 : 2
        try {
            return new Intl.NumberFormat(i18n.language, {
                style: 'currency',
                currency,
                minimumFractionDigits: fractionDigits,
                maximumFractionDigits: fractionDigits
            }).format(value)
        } catch {
            return `${value} ${currency}`
        }
    }

    let progressBlock = <></>
    if (loadState === 'loading') {
        progressBlock = <div className='text-center mb-2'><Spinner animation='border' size='sm' /></div>
    } else if (progress !== undefined && progress.goal > 0) {
        const percent = Math.min(100, Math.round(progress.collected / progress.goal * 100))
        const covered = progress.collected >= progress.goal
        progressBlock = <div className='mb-2'>
            <div className='small mb-1'>
                {covered
                    ? t('donations.covered')
                    : t('donations.progress', {
                        collected: money(progress.collected, progress.currency),
                        goal: money(progress.goal, progress.currency)
                    })}
            </div>
            <ProgressBar now={percent} label={`${percent}%`} variant={covered ? 'success' : 'warning'} />
        </div>
    }

    const text = progress !== undefined
        ? t('donations.text', { goal: money(progress.goal, progress.currency) })
        : t('donations.text_no_goal')

    return <div className='support_hattid_content'>
        <p>{text}</p>
        {progressBlock}
        <a className='support_hattid_bmc_link' href={BUY_ME_A_COFFEE_URL} target='_blank' rel='noopener noreferrer'>
            &#9749; {t('donations.buy_coffee')}
        </a>
    </div>
}

export default SupportHattidContent
