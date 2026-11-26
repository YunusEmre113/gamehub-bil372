import { useCallback, useEffect, useState } from 'react'
import { api } from './api.js'

const PRICE = /^\d{1,10}\.\d{2}$/

function errorText(error) {
  return error?.message || 'İşlem başarısız.'
}

export default function Market({ user, onChange }) {
  const [inventory, setInventory] = useState([])
  const [listings, setListings] = useState([])
  const [listedIds, setListedIds] = useState(new Set())
  const [games, setGames] = useState([])
  const [gameId, setGameId] = useState('')
  const [prices, setPrices] = useState({})
  const [message, setMessage] = useState('')
  const [failed, setFailed] = useState(false)
  const ok = (text) => { setFailed(false); setMessage(text) }
  const fail = (text) => { setFailed(true); setMessage(text) }

  const load = useCallback(async () => {
    try {
      const filter = gameId ? `&gameId=${gameId}` : ''
      const [inv, market, all] = await Promise.all([
        api('/api/inventory?size=100'),
        api(`/api/market/listings?size=100${filter}`),
        // Süzgeç açıkken de hangi eşyaların ilanda olduğu bilinsin diye süzgeçsiz liste
        gameId ? api('/api/market/listings?size=100') : null,
      ])
      setInventory(inv.items)
      setListings(market.items)
      setListedIds(new Set((all || market).items.map((listing) => listing.inventoryItemId)))
    } catch (error) {
      fail(errorText(error))
    }
  }, [gameId])

  useEffect(() => { load() }, [load])

  useEffect(() => {
    api('/api/games?size=100').then((data) => setGames(data?.items || [])).catch(() => setGames([]))
  }, [])

  async function createListing(item) {
    const price = (prices[item.inventoryItemId] || '').trim()
    if (!PRICE.test(price) || Number(price) < 0.01) {
      fail('Fiyat iki ondalıklı olmalı (ör. 12.50) ve en az 0.01 olmalı.')
      return
    }
    try {
      await api('/api/market/listings', {
        method: 'POST',
        body: { inventoryItemId: item.inventoryItemId, price },
      })
      ok(`${item.name} için ilan oluşturuldu.`)
      await load()
      onChange?.()
    } catch (error) {
      fail(errorText(error))
    }
  }

  async function buyListing(listing) {
    try {
      const receipt = await api(`/api/market/listings/${listing.listingId}/purchase`, { method: 'POST' })
      ok(`${listing.itemTypeName} satın alındı: ${receipt.pricePaid}.`)
      await load()
      onChange?.()
    } catch (error) {
      fail(error.code === 'INSUFFICIENT_FUNDS' ? 'Yetersiz bakiye.' : errorText(error))
      await load()
      onChange?.()
    }
  }

  async function cancelListing(listing) {
    try {
      await api(`/api/market/listings/${listing.listingId}/cancel`, { method: 'POST' })
      ok(`${listing.itemTypeName} ilanı iptal edildi.`)
      await load()
      onChange?.()
    } catch (error) {
      fail(errorText(error))
    }
  }

  return (
    <section>
      {message && <p role={failed ? 'alert' : 'status'}>{message}</p>}
      <h2>Envanterim</h2>
      {inventory.length === 0 ? <p>Envanterde eşya yok.</p> : (
        <ul>
          {inventory.map((item) => (
            <li key={item.inventoryItemId}>
              {item.name} {item.rarity ? `(${item.rarity})` : ''}
              {listedIds.has(item.inventoryItemId) ? ' — ilanda' : (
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
      <p>
        <select aria-label="Oyuna göre süz" value={gameId} onChange={(event) => setGameId(event.target.value)}>
          <option value="">Tüm oyunlar</option>
          {games.map((game) => <option key={game.gameId} value={game.gameId}>{game.title}</option>)}
        </select>
      </p>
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
