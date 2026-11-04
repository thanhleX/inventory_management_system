import { useEffect, useState } from 'react';
import { Button, Result, Card, Typography, Descriptions, Spin } from 'antd';
import { useNavigate, useLocation } from 'react-router-dom';
import { CheckCircleOutlined, CloseCircleOutlined, ShoppingOutlined, HistoryOutlined } from '@ant-design/icons';
import paymentServiceApi from '../../api/paymentServiceApi';

const { Text, Title } = Typography;

const PaymentReturnPage = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const [loading, setLoading] = useState(true);
  const [result, setResult] = useState(null);

  useEffect(() => {
    const processPaymentReturn = async () => {
      try {
        if (!location.search) {
          setResult({
            status: 'error',
            title: 'Không tìm thấy thông tin giao dịch',
            subTitle: 'Đường dẫn không hợp lệ hoặc thiếu thông số giao dịch VNPay.',
          });
          setLoading(false);
          return;
        }

        // Gửi toàn bộ query parameters về Backend để kiểm tra chữ ký HMAC-SHA512
        const response = await paymentServiceApi.handlePaymentReturn(location.search);
        const orderData = response?.data || response;

        const params = new URLSearchParams(location.search);
        const responseCode = params.get('vnp_ResponseCode');
        const transactionNo = params.get('vnp_TransactionNo');

        if (responseCode === '00' && orderData?.id) {
          setResult({
            status: 'success',
            title: 'Thanh toán thành công!',
            subTitle: `Giao dịch số ${transactionNo || 'N/A'} đã được hệ thống và VNPay xác thực an toàn.`,
            orderId: orderData.id,
            amount: orderData.finalAmount || 0,
            orderStatus: orderData.status,
          });
        } else {
          setResult({
            status: 'error',
            title: 'Thanh toán không thành công',
            subTitle: 'Giao dịch bị hủy hoặc xảy ra lỗi trong quá trình xử lý qua VNPay.',
            orderId: orderData?.id,
            amount: orderData?.finalAmount || 0,
            orderStatus: orderData?.status,
            code: responseCode,
          });
        }
      } catch (err) {
        console.error('Payment verification failed:', err);
        setResult({
          status: 'error',
          title: 'Xác thực thanh toán thất bại',
          subTitle: err?.message || 'Chữ ký số giao dịch không hợp lệ hoặc đã có lỗi phát sinh trong quá trình đối soát.',
        });
      } finally {
        setLoading(false);
      }
    };

    processPaymentReturn();
  }, [location.search]);

  if (loading) {
    return (
      <div style={{ padding: '100px 0', textAlign: 'center' }}>
        <Spin size="large" tip="Đang kiểm tra và xác thực chữ ký số giao dịch từ VNPay..." />
      </div>
    );
  }

  return (
    <div style={{ padding: '60px 0', background: '#f0f2f5', minHeight: '80vh' }}>
      <div style={{ maxWidth: 700, margin: '0 auto' }}>
        <Card bordered={false} style={{ borderRadius: 12, boxShadow: '0 4px 12px rgba(0,0,0,0.08)' }}>
          <Result
            status={result?.status === 'success' ? 'success' : 'error'}
            title={<Title level={2}>{result?.title}</Title>}
            subTitle={result?.subTitle}
            extra={[
              <Button
                type="primary"
                key="home"
                size="large"
                icon={<ShoppingOutlined />}
                onClick={() => navigate('/')}
              >
                Tiếp tục mua sắm
              </Button>,
              <Button
                key="orders"
                size="large"
                icon={<HistoryOutlined />}
                onClick={() => navigate('/profile')}
              >
                Lịch sử đơn hàng
              </Button>,
            ]}
          >
            {result?.orderId && (
              <div className="payment-details" style={{ marginTop: 24, padding: 24, background: '#fafafa', borderRadius: 8 }}>
                <Descriptions title="Chi tiết giao dịch" column={1} bordered size="small">
                  <Descriptions.Item label="Mã đơn hàng">
                    <Text strong>#{result.orderId}</Text>
                  </Descriptions.Item>
                  {result.amount > 0 && (
                    <Descriptions.Item label="Số tiền thanh toán">
                      <Text type="danger" strong>
                        {new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(result.amount)}
                      </Text>
                    </Descriptions.Item>
                  )}
                  <Descriptions.Item label="Phương thức">VNPay (ATM / QR / Thẻ quốc tế)</Descriptions.Item>
                  <Descriptions.Item label="Trạng thái">
                    {result.status === 'success' ? (
                      <Text type="success">Đã thanh toán hợp lệ <CheckCircleOutlined /></Text>
                    ) : (
                      <Text type="danger">Thất bại / Đã hủy <CloseCircleOutlined /></Text>
                    )}
                  </Descriptions.Item>
                </Descriptions>

                {result.status === 'error' && (
                  <div style={{ marginTop: 20, color: '#666' }}>
                    <Text type="secondary">
                      * Nếu tài khoản của quý khách đã bị trừ tiền nhưng giao dịch báo thất bại, xin vui lòng liên hệ bộ phận hỗ trợ khách hàng kèm mã đơn hàng để được đối soát nhanh chóng.
                    </Text>
                  </div>
                )}
              </div>
            )}
          </Result>
        </Card>
      </div>
    </div>
  );
};

export default PaymentReturnPage;
