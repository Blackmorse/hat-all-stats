import { useEffect, useRef, useState } from 'react'
import { Overlay, Popover } from 'react-bootstrap'
import { useTranslation } from 'react-i18next'
import SupportHattidContent from './SupportHattidContent'
import './SupportHattid.css'

// Gives the mouse time to move from the button to the popover without closing it
const HIDE_DELAY_MS = 300

// "Help Hattid" button for the header. Hovering or clicking it explains the running costs
// and shows how much of this month's costs donations cover
const SupportHattid = () => {
    const { t } = useTranslation()
    const target = useRef<HTMLButtonElement>(null)
    const hideTimer = useRef<number | undefined>(undefined)
    const [show, setShow] = useState(false)

    useEffect(() => () => window.clearTimeout(hideTimer.current), [])

    const open = () => {
        window.clearTimeout(hideTimer.current)
        setShow(true)
    }
    const hideSoon = () => {
        window.clearTimeout(hideTimer.current)
        hideTimer.current = window.setTimeout(() => setShow(false), HIDE_DELAY_MS)
    }

    return <>
        <button ref={target}
                type='button'
                className='support_hattid_button ms-3'
                onClick={open}
                onMouseEnter={open}
                onMouseLeave={hideSoon}>
            &#9749; {t('donations.button')}
        </button>
        <Overlay target={target.current} show={show} placement='bottom' rootClose onHide={() => setShow(false)}>
            <Popover id='support-hattid-popover' className='support_hattid_popover' onMouseEnter={open} onMouseLeave={hideSoon}>
                <Popover.Header as='h3'>{t('donations.title')}</Popover.Header>
                <Popover.Body>
                    <SupportHattidContent />
                </Popover.Body>
            </Popover>
        </Overlay>
    </>
}

export default SupportHattid
