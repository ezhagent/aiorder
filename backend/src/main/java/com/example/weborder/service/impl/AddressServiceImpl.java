package com.example.weborder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.weborder.dto.AddressDTO;
import com.example.weborder.entity.Address;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.mapper.AddressMapper;
import com.example.weborder.service.AddressService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AddressServiceImpl implements AddressService {

    private final AddressMapper addressMapper;

    @Override
    public List<Address> list(Long userId) {
        return addressMapper.selectList(new LambdaQueryWrapper<Address>()
                .eq(Address::getUserId, userId)
                .orderByDesc(Address::getIsDefault)
                .orderByDesc(Address::getId));
    }

    @Override
    @Transactional
    public Address create(Long userId, AddressDTO dto) {
        Address address = new Address();
        address.setUserId(userId);
        applyDto(address, dto);
        if (address.getIsDefault() == 1) {
            unsetCurrentDefault(userId);
        }
        addressMapper.insert(address);
        return address;
    }

    @Override
    @Transactional
    public Address update(Long userId, Long addressId, AddressDTO dto) {
        Address address = getOwnAddress(userId, addressId);
        applyDto(address, dto);
        if (address.getIsDefault() == 1) {
            unsetCurrentDefault(userId);
        }
        addressMapper.updateById(address);
        return address;
    }

    @Override
    public void delete(Long userId, Long addressId) {
        Address address = getOwnAddress(userId, addressId);
        addressMapper.deleteById(address.getId());
    }

    @Override
    @Transactional
    public void setDefault(Long userId, Long addressId) {
        Address address = getOwnAddress(userId, addressId);
        unsetCurrentDefault(userId);
        address.setIsDefault(1);
        addressMapper.updateById(address);
    }

    private void unsetCurrentDefault(Long userId) {
        addressMapper.update(null, new LambdaUpdateWrapper<Address>()
                .eq(Address::getUserId, userId)
                .eq(Address::getIsDefault, 1)
                .set(Address::getIsDefault, 0));
    }

    private void applyDto(Address address, AddressDTO dto) {
        address.setReceiver(dto.getReceiver());
        address.setPhone(dto.getPhone());
        address.setProvince(dto.getProvince());
        address.setCity(dto.getCity());
        address.setDistrict(dto.getDistrict());
        address.setDetailAddress(dto.getDetailAddress());
        address.setIsDefault(dto.getIsDefault() != null && dto.getIsDefault() == 1 ? 1 : 0);
    }

    private Address getOwnAddress(Long userId, Long addressId) {
        Address address = addressMapper.selectById(addressId);
        if (address == null || !address.getUserId().equals(userId)) {
            throw new BusinessException("error.address.notfound");
        }
        return address;
    }
}
