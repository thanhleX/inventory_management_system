import { create } from 'zustand';
import wishlistApi from '../api/wishlistApi';

const useWishlistStore = create((set, get) => ({
  wishlistIds: [],
  loading: false,

  fetchWishlistIds: async () => {
    try {
      const res = await wishlistApi.getIds();
      const ids = res.data?.data || res.data || [];
      set({ wishlistIds: ids });
    } catch (error) {
      // Not logged in or error
      set({ wishlistIds: [] });
    }
  },

  isWishlisted: (productId) => {
    return get().wishlistIds.includes(productId);
  },

  toggleWishlist: async (productId) => {
    const currentIds = get().wishlistIds;
    const exists = currentIds.includes(productId);
    
    // Optimistic UI update
    const nextIds = exists
      ? currentIds.filter(id => id !== productId)
      : [...currentIds, productId];
    set({ wishlistIds: nextIds });

    try {
      const res = await wishlistApi.toggle(productId);
      const isAdded = res.data?.data?.isWishlisted;
      if (typeof isAdded === 'boolean') {
        set({
          wishlistIds: isAdded
            ? Array.from(new Set([...get().wishlistIds, productId]))
            : get().wishlistIds.filter(id => id !== productId)
        });
      }
      return isAdded;
    } catch (err) {
      // Revert on error
      set({ wishlistIds: currentIds });
      throw err;
    }
  },

  clearWishlist: () => set({ wishlistIds: [] })
}));

export default useWishlistStore;
