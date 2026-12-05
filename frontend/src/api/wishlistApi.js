import axiosClient from './axiosClient';

const wishlistApi = {
  toggle(productId) {
    return axiosClient.post(`/wishlist/toggle/${productId}`);
  },

  getIds() {
    return axiosClient.get('/wishlist/ids');
  },

  getWishlist(params) {
    return axiosClient.get('/wishlist', { params });
  },

  remove(productId) {
    return axiosClient.delete(`/wishlist/${productId}`);
  }
};

export default wishlistApi;
