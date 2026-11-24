import { useCallback, useEffect, useState } from 'react'
import { api } from './api.js'

const PRICE = /^\d{1,10}\.\d{2}$/

function errorText(error) {
  return error?.message || 'İşlem başarısız.'
}

export default function Market({ user }) {
  const [inventory, setInventory] = useState([])
  const [listings, setListings] = useState([])
  const [prices, setPrices] = useState({})
  const [message, setMessage] = useState('')

  const load = useCallback(async () => {
    try {
      const [inv, market] = await Promise.all([
        api('/api/inventory?size=100'),
        api('/api/market/listings?size=100'),
      ])
      setInventory(inv.items)
      setListings(market.items)
    } catch (error) {
      setMessage(errorText(error))
    }
  }, [])

  useEffect(() => { load() }, [load])

  const activeItemIds = new Set(listings.map((listing) => listing.inventoryItemId))

  async function createListing(item) {
    const price = (prices[item.inventoryItemId] || '').trim()
    if (!PRICE.test(price) || Number(price) < 0.01) {
      setMessage('Fiyat iki ondalıklı olmalı (ör. 12.50) ve en az 0.01 olmalı.')
      return
    }
    try {
      await api('/api/market/listings', {
        method: 'POST',
        body: { inventoryItemId: item.inventoryItemId, price },
      })
      setMessage(`${item.name} için ilan oluşturuldu.`)
      await load()
    } catch (error) {
      setMessage(errorText(error))
    }
  }

  async function buyListing(listing) {
    try {
      const receipt = await api(`/api/market/listings/${listing.listingId}/purchase`, { method: 'POST' })
      setMessage(`${listing.itemTypeName} satın alındı: ${receipt.pricePaid}.`)
      await load()
    } catch (error) {
      setMessage(error.code === 'INSUFFICIENT_FUNDS' ? 'Yetersiz bakiye.' : errorText(error))
      await load()
    }
  }

  async function cancelListing(listing) {
    try {
      await api(`/api/market/listings/${listing.listingId}/cancel`, { method: 'POST' })
      setMessage(`${listing.itemTypeName} ilanı iptal edildi.`)
      await load()
    } catch (error) {
      setMessage(errorText(error))
    }
  }

  return (
    <section>
      {message && <p role="status">{message}</p>}
      <h2>Envanterim</h2>
      {inventory.length === 0 ? <p>Envanterde eşya yok.</p> : (
        <ul>
          {inventory.map((item) => (
            <li key={item.inventoryItemId}>
              {item.name} {item.rarity ? `(${item.rarity})` : ''}
              {activeItemIds.has(item.inventoryItemId) ? ' — ilanda' : (
                <>
                  {' '}
                  <input
                    aria-label={`${item.name} fiyatı`}
                    placeholder="12.50"
                    value={prices[item.inventoryItemId] || ''}
                    onChange={(event) => setPrices({ ...prices, [item.inventoryItemId]: event.target.value })}
                  />
                  <button type="button" onClick={() => createListing(item)}>İlan ver</button>
                </>
              )}
            </li>
          ))}
        </ul>
      )}
      <h2>Pazar</h2>
      {listings.length === 0 ? <p>Aktif ilan yok.</p> : (
        <ul>
          {listings.map((listing) => (
            <li key={listing.listingId}>
              {listing.itemTypeName} — {listing.price} (komisyon %{listing.commissionRateLocked})
              {listing.sellerId === user.userId ? (
                <button type="button" onClick={() => cancelListing(listing)}>İptal et</button>
              ) : (
                <button type="button" onClick={() => buyListing(listing)}>Satın al</button>
              )}
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
