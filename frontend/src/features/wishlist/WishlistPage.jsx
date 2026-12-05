import { useEffect, useState } from 'react';
import { Row, Col, Typography, Empty, Button, Spin, message, Pagination } from 'antd';
import { HeartFilled, ArrowRightOutlined } from '@ant-design/icons';
import { Link, useNavigate } from 'react-router-dom';
import wishlistApi from '../../api/wishlistApi';
import ProductCard from '../product/components/ProductCard';
import useWishlistStore from '../../store/wishlistStore';

const { Title, Text } = Typography;

const WishlistPage = () => {
  const navigate = useNavigate();
  const [products, setProducts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [pagination, setPagination] = useState({ page: 1, size: 8, total: 0 });
  const { wishlistIds, fetchWishlistIds } = useWishlistStore();

  const fetchWishlist = async (page = 1) => {
    setLoading(true);
    try {
      const res = await wishlistApi.getWishlist({ page: page - 1, size: pagination.size });
      const data = res.data?.data || res.data || {};
      setProducts(data.content || []);
      setPagination({
        page,
        size: data.size || pagination.size,
        total: data.totalElements || 0
      });
    } catch (err) {
      console.error('Lỗi khi tải wishlist:', err);
      message.error('Không thể tải danh sách yêu thích');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchWishlist(1);
    fetchWishlistIds();
  }, []);

  // Khi danh sách id trong store thay đổi (ví dụ user vừa bỏ thích), cập nhật lại trang
  useEffect(() => {
    if (products.length > 0) {
      setProducts(prev => prev.filter(p => wishlistIds.includes(p.id)));
    }
  }, [wishlistIds]);

  return (
    <div style={{ maxWidth: 1200, margin: '30px auto', padding: '0 20px' }}>
      <div style={{ display: 'flex', alignItems: 'center', gap: 12, marginBottom: 24 }}>
        <HeartFilled style={{ fontSize: 28, color: '#ff4d4f' }} />
        <div>
          <Title level={2} style={{ margin: 0 }}>Sản phẩm yêu thích</Title>
          <Text type="secondary">
            Bạn đang có {pagination.total} sản phẩm trong danh sách yêu thích
          </Text>
        </div>
      </div>

      {loading ? (
        <div style={{ textAlign: 'center', padding: '80px 0' }}>
          <Spin size="large" />
        </div>
      ) : products.length === 0 ? (
        <div style={{
          background: '#fff',
          borderRadius: 16,
          padding: '60px 20px',
          textAlign: 'center',
          boxShadow: '0 4px 16px rgba(0,0,0,0.03)'
        }}>
          <Empty
            image={Empty.PRESENTED_IMAGE_SIMPLE}
            description={
              <div>
                <Title level={4} style={{ color: '#595959' }}>Danh sách yêu thích đang trống</Title>
                <Text type="secondary">Hãy bấm vào biểu tượng trái tim ở các sản phẩm bạn ưng ý để lưu lại xem sau nhé!</Text>
              </div>
            }
          >
            <Button
              type="primary"
              size="large"
              icon={<ArrowRightOutlined />}
              onClick={() => navigate('/products')}
              style={{ marginTop: 16, borderRadius: 8 }}
            >
              Khám phá sản phẩm ngay
            </Button>
          </Empty>
        </div>
      ) : (
        <>
          <Row gutter={[20, 24]}>
            {products.map(product => (
              <Col xs={24} sm={12} md={8} lg={6} key={product.id}>
                <ProductCard product={product} />
              </Col>
            ))}
          </Row>

          {pagination.total > pagination.size && (
            <div style={{ textAlign: 'center', marginTop: 36 }}>
              <Pagination
                current={pagination.page}
                pageSize={pagination.size}
                total={pagination.total}
                onChange={(page) => fetchWishlist(page)}
                showSizeChanger={false}
              />
            </div>
          )}
        </>
      )}
    </div>
  );
};

export default WishlistPage;
